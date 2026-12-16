import { useState } from "react";
import { Link, useParams } from "react-router-dom";
import { api } from "../api.js";
import { useApp } from "../context.jsx";
import { FORMAT, date, money } from "../format.js";
import { useAsync } from "../useAsync.js";
import AsyncState from "../components/AsyncState.jsx";
import Cover from "../components/Cover.jsx";
import ProductCard from "../components/ProductCard.jsx";

export default function Product() {
  const { id } = useParams();
  const { addToCart, run } = useApp();
  const [qty, setQty] = useState(1);
  const state = useAsync(
    () => Promise.all([api("GET", "/products/" + id), api("GET", "/products/" + id + "/related?limit=4")]),
    [id],
  );
  if (!state.data) return <AsyncState {...state} />;

  const [p, rel] = state.data;
  const related = [...rel.upSell, ...rel.crossSell].filter((x, i, a) => a.findIndex((y) => y.id === x.id) === i);

  return (
    <>
      <p><Link to="/">← Voltar ao catálogo</Link></p>
      <h1>{p.title}</h1>
      <div className="box detail">
        <Cover product={p} large />
        <div>
          <p className="muted">{(p.authors || []).map((a) => a.name).join(", ") + (p.brand ? " · " + p.brand.name : "")}</p>
          <p>{p.description || p.shortDescription}</p>
          <p className="small muted">
            {[FORMAT[p.format], p.language, p.isbn && "ISBN " + p.isbn, p.averageRating != null && "Nota " + p.averageRating]
              .filter(Boolean).join(" · ")}
          </p>
          <p className="price">{money(p.price)}</p>
          <p className={"small " + (p.available ? "muted" : "error")}>
            {p.available ? `Entrega prevista: ${date(p.estimatedDeliveryDate)} · ${p.stockQuantity} em estoque` : "Indisponível"}
          </p>
          <div className="row">
            <input type="number" min={1} value={qty} style={{ width: 72 }} onChange={(e) => setQty(e.target.value)} />
            <button className="btn" disabled={!p.available} onClick={run(() => addToCart(p.id, Number(qty) || 1))}>
              Adicionar ao carrinho
            </button>
          </div>
        </div>
      </div>
      {related.length > 0 && (
        <>
          <h2>Livros relacionados</h2>
          <div className="grid">{related.map((x) => <ProductCard key={x.id} product={x} />)}</div>
        </>
      )}
    </>
  );
}
