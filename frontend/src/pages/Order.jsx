import { Link, Navigate, useNavigate, useParams, useSearchParams } from "react-router-dom";
import { api } from "../api.js";
import { useApp } from "../context.jsx";
import { STATUS, date, dateTime, money } from "../format.js";
import { useAsync } from "../useAsync.js";
import AsyncState from "../components/AsyncState.jsx";

export function useReorder() {
  const { setCartCount, toast } = useApp();
  const navigate = useNavigate();
  return async (orderId) => {
    const cart = await api("POST", `/orders/${orderId}/reorder`);
    setCartCount(cart.itemCount);
    toast("Itens adicionados ao carrinho");
    navigate("/cart");
  };
}

export default function Order() {
  const { id } = useParams();
  const [params] = useSearchParams();
  const { token, run, toast } = useApp();
  const reorder = useReorder();
  const state = useAsync(() => (token ? api("GET", "/orders/" + id) : null), [token, id]);

  if (!token) return <Navigate to="/login" replace />;
  const o = state.data;
  if (!o) return <AsyncState {...state} />;

  const cancel = run(async () => {
    if (!window.confirm("Cancelar este pedido?")) return;
    await api("POST", `/orders/${id}/cancel`, { body: {} });
    toast("Pedido cancelado");
    state.reload();
  });
  const t = o.totals;
  const a = o.shippingAddress;
  const row = (label, value, cls) => <div className={cls}><dt>{label}</dt><dd style={{ margin: 0 }}>{value}</dd></div>;

  return (
    <>
      <p><Link to="/orders">← Meus pedidos</Link></p>
      {params.get("paid") && <div className="banner ok">Pagamento aprovado! Sua compra foi realizada com sucesso.</div>}
      <h1>Pedido #{o.id.slice(0, 8)} <span className={"status " + o.status}>{STATUS[o.status]}</span></h1>
      <p className="muted">
        {"Realizado em " + dateTime(o.createdAt) + (o.estimatedDeliveryDate ? " · Entrega prevista: " + date(o.estimatedDeliveryDate) : "")}
      </p>
      <table>
        <thead><tr><th>Livro</th><th>Qtd.</th><th className="num">Subtotal</th></tr></thead>
        <tbody>
          {o.items.map((i) => (
            <tr key={i.id}><td>{i.product.title}</td><td>{i.quantity}</td><td className="num">{money(i.subtotal)}</td></tr>
          ))}
        </tbody>
      </table>
      <div className="cols" style={{ marginTop: 16 }}>
        <div className="box">
          <strong>Entrega</strong>
          <p>
            {`${a.firstName} ${a.lastName}`}<br />
            {`${a.line1}${a.line2 ? ", " + a.line2 : ""}`}<br />
            {`${a.city}/${a.state} · ${a.postalCode}`}
          </p>
          {o.payment && <p className="muted small">{`Pagamento: ${o.payment.method} ${o.payment.maskedInstrument || ""} · ${o.payment.status}`}</p>}
        </div>
        <dl className="totals box">
          {row("Itens", money(t.itemsTotal))}
          {row("Imposto", money(t.tax))}
          {row("Frete", money(t.deliveryCharges))}
          {t.discount.amount > 0 && row("Descontos", "− " + money(t.discount), "discount")}
          {row("Total", money(t.grandTotal), "grand")}
        </dl>
      </div>
      <div className="actions">
        {o.status === "PENDING_PAYMENT" && <Link className="btn" to={"/pay/" + o.id}>Pagar agora</Link>}
        {o.cancellable && <button className="btn danger" onClick={cancel}>Cancelar pedido</button>}
        <button className="btn secondary" onClick={run(() => reorder(o.id))}>Comprar novamente</button>
      </div>
      {o.cancellable && <p className="muted small">{"Cancelamento permitido até " + dateTime(o.cancellableUntil) + "."}</p>}
      {o.status === "CANCELLED" && <p className="muted small">{"Cancelado em " + dateTime(o.cancelledAt) + "."}</p>}
    </>
  );
}
