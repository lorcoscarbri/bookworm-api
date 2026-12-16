import { useEffect, useMemo, useState } from "react";
import { Navigate, useNavigate } from "react-router-dom";
import { api } from "../api.js";
import { useApp } from "../context.jsx";
import { money } from "../format.js";
import { useAsync } from "../useAsync.js";
import AsyncState from "../components/AsyncState.jsx";

const ADDRESS_FIELDS = [
  ["firstName", "Nome"], ["lastName", "Sobrenome"], ["line1", "Endereço"], ["line2", "Complemento", true],
  ["city", "Cidade"], ["state", "Estado"], ["postalCode", "CEP"], ["country", "País (2 letras)"], ["phone", "Telefone"],
];
const EMPTY_ADDRESS = { firstName: "", lastName: "", line1: "", line2: "", city: "", state: "", postalCode: "", country: "BR", phone: "" };

function Totals({ totals, error }) {
  if (error) return <p className="error">{error}</p>;
  if (!totals) return null;
  const row = (label, value, cls) => <div className={cls} key={label}><dt>{label}</dt><dd style={{ margin: 0 }}>{value}</dd></div>;
  return (
    <dl className="totals">
      {row("Itens", money(totals.itemsTotal))}
      {row("Imposto", money(totals.tax))}
      {row("Frete", money(totals.deliveryCharges))}
      {totals.couponDiscount.amount > 0 && row("Cupom", "− " + money(totals.couponDiscount), "discount")}
      {totals.giftPointsDiscount.amount > 0 && row("Pontos", "− " + money(totals.giftPointsDiscount), "discount")}
      {row("Total", money(totals.grandTotal), "grand")}
    </dl>
  );
}

export default function Checkout() {
  const { token, run, setCartCount } = useApp();
  const navigate = useNavigate();
  const state = useAsync(
    () => (token ? Promise.all([api("GET", "/cart"), api("GET", "/addresses"), api("GET", "/members/me/gift-points")]) : null),
    [token],
  );
  const [addressId, setAddressId] = useState(null);
  const [address, setAddress] = useState(EMPTY_ADDRESS);
  const [saveAddress, setSaveAddress] = useState(true);
  const [coupon, setCoupon] = useState("");
  const [points, setPoints] = useState(0);
  const [quote, setQuote] = useState({ totals: null, error: null });

  const [cart, addresses, giftPoints] = state.data || [];
  const selected = addressId ?? addresses?.items[0]?.id ?? "new";
  const isNew = selected === "new";

  // recalcula os totais quando o cupom, os pontos ou o endereço mudam
  const quoteKey = useMemo(() => JSON.stringify([coupon.trim(), points, isNew ? null : selected, !!cart]), [coupon, points, isNew, selected, cart]);
  useEffect(() => {
    if (!cart) return;
    let cancelled = false;
    api("POST", "/checkout/quote", {
      body: { couponCode: coupon.trim() || undefined, giftPointsToRedeem: Number(points) || 0, shippingAddressId: isNew ? undefined : selected },
    }).then(
      (totals) => !cancelled && setQuote({ totals, error: null }),
      (e) => !cancelled && setQuote({ totals: null, error: e.full || e.message }),
    );
    return () => { cancelled = true; };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [quoteKey]);

  if (!token) return <Navigate to="/login" replace />;
  if (!state.data) return <AsyncState {...state} />;
  if (!cart.items.length) return <Navigate to="/cart" replace />;

  const place = run(async (e) => {
    e.preventDefault();
    const body = { couponCode: coupon.trim() || undefined, giftPointsToRedeem: Number(points) || 0 };
    if (isNew) {
      body.shippingAddress = Object.fromEntries(Object.entries(address).map(([k, v]) => [k, v.trim() || undefined]));
      body.saveAddress = saveAddress;
    } else {
      body.shippingAddressId = selected;
    }
    const order = await api("POST", "/orders", { body });
    setCartCount(0);
    navigate("/pay/" + order.id);
  });

  return (
    <>
      <h1>Finalizar compra</h1>
      <form className="cols" onSubmit={place}>
        <div className="form">
          <label><span>Endereço de entrega</span>
            <select value={selected} onChange={(e) => setAddressId(e.target.value)}>
              {addresses.items.map((a) => (
                <option key={a.id} value={a.id}>{`${a.firstName} ${a.lastName} — ${a.line1}, ${a.city}/${a.state}`}</option>
              ))}
              <option value="new">+ Novo endereço</option>
            </select>
          </label>
          {isNew && (
            <fieldset>
              {ADDRESS_FIELDS.map(([key, label, optional]) => (
                <label key={key}><span>{label}</span>
                  <input required={!optional} value={address[key]} maxLength={key === "country" ? 2 : undefined}
                    onChange={(e) => setAddress((a) => ({ ...a, [key]: e.target.value }))} />
                </label>
              ))}
              <label className="check">
                <input type="checkbox" checked={saveAddress} onChange={(e) => setSaveAddress(e.target.checked)} />
                <span>Salvar este endereço</span>
              </label>
            </fieldset>
          )}
          <label><span>Cupom de desconto</span>
            <input placeholder="Cupom (ex.: BOOK10)" value={coupon} onChange={(e) => setCoupon(e.target.value)} />
          </label>
          <label><span>{`Pontos de presente (saldo: ${giftPoints.balance} · 1 ponto = ${money(giftPoints.pointValue)})`}</span>
            <input type="number" min={0} max={giftPoints.balance} value={points} style={{ width: 100 }}
              onChange={(e) => setPoints(e.target.value)} />
          </label>
        </div>
        <div>
          <div className="box">
            <strong>{cart.itemCount} item(ns)</strong>
            <Totals totals={quote.totals} error={quote.error} />
          </div>
          <div className="actions"><button className="btn" type="submit">Confirmar pedido</button></div>
        </div>
      </form>
    </>
  );
}
