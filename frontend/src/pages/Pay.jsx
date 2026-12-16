import { useState } from "react";
import { Link, Navigate, useNavigate, useParams } from "react-router-dom";
import { api } from "../api.js";
import { useApp } from "../context.jsx";
import { money } from "../format.js";
import { useAsync } from "../useAsync.js";
import AsyncState from "../components/AsyncState.jsx";

const CARD_METHODS = ["CREDIT_CARD", "DEBIT_CARD"];

/** Uma chave por pedido: reenviar o formulário não cobra duas vezes. */
function idempotencyKey(orderId, renew) {
  const k = "idem-" + orderId;
  if (renew || !sessionStorage.getItem(k)) sessionStorage.setItem(k, crypto.randomUUID());
  return sessionStorage.getItem(k);
}

export default function Pay() {
  const { orderId } = useParams();
  const { token, member, run } = useApp();
  const navigate = useNavigate();
  const state = useAsync(
    () => (token ? Promise.all([api("GET", "/orders/" + orderId), api("GET", "/payment-methods")]) : null),
    [token, orderId],
  );
  const [method, setMethod] = useState(null);
  const [card, setCard] = useState({ cardNumber: "", nameOnCard: "", cvv: "", expiry: "" });
  const [upiId, setUpiId] = useState("");
  const [busy, setBusy] = useState(false);

  if (!token) return <Navigate to="/login" replace />;
  if (!state.data) return <AsyncState {...state} />;

  const [order, methods] = state.data;
  if (order.status !== "PENDING_PAYMENT") return <Navigate to={"/order/" + orderId} replace />;

  const enabled = methods.items.filter((m) => m.enabled);
  const current = method ?? enabled[0]?.code;
  const setField = (key) => (e) => setCard((c) => ({ ...c, [key]: e.target.value }));

  const pay = run(async (e) => {
    e.preventDefault();
    const body = { method: current };
    if (CARD_METHODS.includes(current)) {
      Object.assign(body, {
        cardNumber: card.cardNumber.replace(/\s/g, ""), nameOnCard: card.nameOnCard || member?.name || "",
        cvv: card.cvv, expiry: card.expiry,
      });
    } else if (current === "UPI") {
      body.upiId = upiId;
    }
    setBusy(true);
    try {
      await api("POST", `/orders/${orderId}/payments`, { body, headers: { "Idempotency-Key": idempotencyKey(orderId) } });
      sessionStorage.removeItem("idem-" + orderId);
      navigate(`/order/${orderId}?paid=1`);
    } catch (err) {
      if (err.status === 402) idempotencyKey(orderId, true); // nova tentativa = nova chave
      throw err;
    } finally {
      setBusy(false);
    }
  });

  return (
    <>
      <h1>Pagamento</h1>
      <p className="muted">
        Pedido <Link to={"/order/" + order.id}>#{order.id.slice(0, 8)}</Link> · Cartões terminados em 0002 são recusados (simulação).
      </p>
      <form className="form" onSubmit={pay}>
        <label><span>Forma de pagamento</span>
          <select value={current} onChange={(e) => setMethod(e.target.value)}>
            {enabled.map((m) => <option key={m.code} value={m.code}>{m.name}</option>)}
          </select>
        </label>
        {CARD_METHODS.includes(current) && (
          <fieldset>
            <label><span>Número do cartão</span>
              <input inputMode="numeric" autoComplete="cc-number" placeholder="Número do cartão" required
                value={card.cardNumber} onChange={setField("cardNumber")} />
            </label>
            <label><span>Nome no cartão</span>
              <input autoComplete="cc-name" required value={card.nameOnCard || member?.name || ""} onChange={setField("nameOnCard")} />
            </label>
            <div className="row">
              <label><span>Validade</span>
                <input placeholder="MM/AAAA" maxLength={7} autoComplete="cc-exp" required style={{ width: 110 }}
                  value={card.expiry} onChange={setField("expiry")} />
              </label>
              <label><span>CVV</span>
                <input inputMode="numeric" maxLength={4} autoComplete="cc-csc" required style={{ width: 90 }}
                  value={card.cvv} onChange={setField("cvv")} />
              </label>
            </div>
          </fieldset>
        )}
        {current === "UPI" && (
          <fieldset>
            <label><span>UPI ID</span>
              <input placeholder="usuario@banco" required value={upiId} onChange={(e) => setUpiId(e.target.value)} />
            </label>
          </fieldset>
        )}
        {current === "WALLET" && <fieldset><p className="muted">O valor será cobrado da sua carteira.</p></fieldset>}
        <button className="btn" type="submit" disabled={busy}>{`Pagar ${money(order.totals.grandTotal)}`}</button>
      </form>
    </>
  );
}
