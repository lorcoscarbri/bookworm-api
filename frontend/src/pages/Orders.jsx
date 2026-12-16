import { Link, Navigate, useSearchParams } from "react-router-dom";
import { api } from "../api.js";
import { useApp } from "../context.jsx";
import { STATUS, dateTime, money } from "../format.js";
import { useAsync } from "../useAsync.js";
import AsyncState from "../components/AsyncState.jsx";
import { useReorder } from "./Order.jsx";

export default function Orders() {
  const { token, run } = useApp();
  const reorder = useReorder();
  const [params, setParams] = useSearchParams();
  const page = Number(params.get("page") || 0);
  const state = useAsync(() => (token ? api("GET", `/orders?size=10&page=${page}`) : null), [token, page]);

  if (!token) return <Navigate to="/login" replace />;
  const r = state.data;
  if (!r) return <AsyncState {...state} />;

  const goto = (n) => setParams({ page: n });

  return (
    <>
      <h1>Meus pedidos</h1>
      {r.items.length ? (
        <table>
          <thead>
            <tr><th>Pedido</th><th>Data</th><th>Status</th><th className="num">Total</th><th /></tr>
          </thead>
          <tbody>
            {r.items.map((o) => (
              <tr key={o.id}>
                <td><Link to={"/order/" + o.id}>#{o.id.slice(0, 8)}</Link></td>
                <td>{dateTime(o.createdAt)}</td>
                <td><span className={"status " + o.status}>{STATUS[o.status]}</span></td>
                <td className="num">{money(o.totals.grandTotal)}</td>
                <td className="num"><button className="btn link" onClick={run(() => reorder(o.id))}>Comprar novamente</button></td>
              </tr>
            ))}
          </tbody>
        </table>
      ) : (
        <p className="muted">Você ainda não fez pedidos.</p>
      )}
      {r.page.totalPages > 1 && (
        <div className="pager">
          <button className="btn secondary" disabled={page === 0} onClick={() => goto(page - 1)}>Anterior</button>
          <span>Página {page + 1} de {r.page.totalPages}</span>
          <button className="btn secondary" disabled={page + 1 >= r.page.totalPages} onClick={() => goto(page + 1)}>Próxima</button>
        </div>
      )}
    </>
  );
}
