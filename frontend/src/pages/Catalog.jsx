import { useEffect, useState } from "react";
import { useSearchParams } from "react-router-dom";
import { api } from "../api.js";
import { useApp } from "../context.jsx";
import { FORMAT } from "../format.js";
import { useAsync } from "../useAsync.js";
import AsyncState from "../components/AsyncState.jsx";
import ProductCard from "../components/ProductCard.jsx";

const SORTS = [
  ["relevance", "Relevância"], ["best_selling", "Mais vendidos"], ["newest", "Lançamentos"],
  ["price_asc", "Menor preço"], ["price_desc", "Maior preço"],
];
const FILTERS = ["q", "categoryId", "brandId", "format", "sort"];

export default function Catalog() {
  const { token } = useApp();
  const [params, setParams] = useSearchParams();
  const [draft, setDraft] = useState(() => Object.fromEntries(FILTERS.map((k) => [k, params.get(k) || ""])));
  const page = Number(params.get("page") || 0);

  // mantém os campos em sincronia quando a URL muda (ex.: botão voltar)
  useEffect(() => {
    setDraft(Object.fromEntries(FILTERS.map((k) => [k, params.get(k) || ""])));
  }, [params]);

  const options = useAsync(
    () => Promise.all([api("GET", "/categories"), api("GET", "/brands")]),
    [],
  );
  const query = params.toString();
  const result = useAsync(() => {
    const q = new URLSearchParams(params);
    q.set("size", "12");
    return api("GET", "/products?" + q);
  }, [query]);
  const hasFilters = query === "";
  const recommended = useAsync(
    () => (token && hasFilters ? api("GET", "/recommendations?limit=4").catch(() => null) : null),
    [token, hasFilters],
  );

  const apply = (next) => {
    const out = new URLSearchParams();
    for (const k of FILTERS) {
      if (next[k] && !(k === "sort" && next[k] === "relevance")) out.set(k, next[k]);
    }
    setParams(out);
  };
  const change = (key) => (e) => {
    const next = { ...draft, [key]: e.target.value };
    setDraft(next);
    if (key !== "q") apply(next);
  };
  const goto = (n) => { const out = new URLSearchParams(params); out.set("page", n); setParams(out); };

  const [categories, brands] = options.data || [{ items: [] }, { items: [] }];
  const items = result.data?.items;
  const pageInfo = result.data?.page;

  return (
    <>
      <h1>Catálogo</h1>
      <form className="filters" onSubmit={(e) => { e.preventDefault(); apply(draft); }}>
        <input type="search" placeholder="Buscar por título, autor ou ISBN" value={draft.q} onChange={change("q")} />
        <select value={draft.categoryId} onChange={change("categoryId")}>
          <option value="">Todas as categorias</option>
          {categories.items.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
        </select>
        <select value={draft.brandId} onChange={change("brandId")}>
          <option value="">Todas as marcas</option>
          {brands.items.map((b) => <option key={b.id} value={b.id}>{b.name}</option>)}
        </select>
        <select value={draft.format} onChange={change("format")}>
          <option value="">Todos os formatos</option>
          {Object.entries(FORMAT).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
        </select>
        <select value={draft.sort || "relevance"} onChange={change("sort")}>
          {SORTS.map(([v, l]) => <option key={v} value={v}>{l}</option>)}
        </select>
        <button className="btn" type="submit">Buscar</button>
      </form>

      <AsyncState {...result} />
      {items && (items.length
        ? <div className="grid">{items.map((p) => <ProductCard key={p.id} product={p} />)}</div>
        : <p className="muted">Nenhum livro encontrado.</p>)}
      {pageInfo && pageInfo.totalPages > 1 && (
        <div className="pager">
          <button className="btn secondary" disabled={page === 0} onClick={() => goto(page - 1)}>Anterior</button>
          <span>Página {pageInfo.page + 1} de {pageInfo.totalPages}</span>
          <button className="btn secondary" disabled={pageInfo.page + 1 >= pageInfo.totalPages} onClick={() => goto(page + 1)}>Próxima</button>
        </div>
      )}

      {recommended.data?.items?.length > 0 && (
        <>
          <h2>Recomendados para você</h2>
          <div className="grid">{recommended.data.items.map((p) => <ProductCard key={p.id} product={p} />)}</div>
        </>
      )}
    </>
  );
}
