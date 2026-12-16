import { Link } from "react-router-dom";
import { useApp } from "../context.jsx";
import { FORMAT, date, money } from "../format.js";
import Cover from "./Cover.jsx";

export default function ProductCard({ product: p }) {
  const { addToCart, run } = useApp();
  return (
    <div className="card">
      <Link to={"/product/" + p.id} aria-label={p.title}><Cover product={p} /></Link>
      <Link className="title" to={"/product/" + p.id}>{p.title}</Link>
      <span className="muted small">{(p.authors || []).map((a) => a.name).join(", ")}</span>
      <span className="muted small">{[FORMAT[p.format], p.language].filter(Boolean).join(" · ")}</span>
      <span className="price">{money(p.price)}</span>
      <span className={"small " + (p.available ? "muted" : "error")}>
        {p.available ? "Entrega prevista: " + date(p.estimatedDeliveryDate) : "Indisponível"}
      </span>
      <span className="spacer" />
      <button className="btn" disabled={!p.available} onClick={run(() => addToCart(p.id))}>
        Adicionar ao carrinho
      </button>
    </div>
  );
}
