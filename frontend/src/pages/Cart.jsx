import { useEffect } from "react";
import { Link, Navigate } from "react-router-dom";
import { api } from "../api.js";
import { useApp } from "../context.jsx";
import { money } from "../format.js";
import { useAsync } from "../useAsync.js";
import AsyncState from "../components/AsyncState.jsx";

export default function Cart() {
  const { token, run, setCartCount } = useApp();
  const state = useAsync(() => (token ? api("GET", "/cart") : null), [token]);
  const cart = state.data;

  useEffect(() => { if (cart) setCartCount(cart.itemCount); }, [cart, setCartCount]);

  if (!token) return <Navigate to="/login" replace />;
  if (!cart) return <AsyncState {...state} />;

  const changeQty = run(async (item, value) => {
    const n = Number(value);
    if (Number.isInteger(n) && n >= 1) await api("PATCH", "/cart/items/" + item.id, { body: { quantity: n } });
    state.reload();
  });
  const remove = run(async (item) => { await api("DELETE", "/cart/items/" + item.id); state.reload(); });
  const clear = run(async () => { await api("DELETE", "/cart"); state.reload(); });

  if (!cart.items.length) {
    return (
      <>
        <h1>Carrinho</h1>
        <p className="muted">Seu carrinho está vazio.</p>
        <Link to="/">Ver catálogo</Link>
      </>
    );
  }

  return (
    <>
      <h1>Carrinho</h1>
      <table>
        <thead>
          <tr><th>Livro</th><th className="num">Preço</th><th>Qtd.</th><th className="num">Subtotal</th><th /></tr>
        </thead>
        <tbody>
          {cart.items.map((i) => (
            <tr key={i.id}>
              <td><Link to={"/product/" + i.product.id}>{i.product.title}</Link></td>
              <td className="num">{money(i.unitPrice)}</td>
              <td>
                <input type="number" min={1} defaultValue={i.quantity} key={i.id + ":" + i.quantity}
                  onChange={(e) => e.target.dataset.dirty = "1"}
                  onBlur={(e) => e.target.dataset.dirty && changeQty(i, e.target.value)} />
              </td>
              <td className="num">{money(i.subtotal)}</td>
              <td className="num"><button className="btn link" onClick={() => remove(i)}>Remover</button></td>
            </tr>
          ))}
        </tbody>
      </table>
      <p className="num" style={{ textAlign: "right" }}><strong>Subtotal: {money(cart.subtotal)}</strong></p>
      <div className="actions">
        <Link className="btn" to="/checkout">Finalizar compra</Link>
        <button className="btn secondary" onClick={clear}>Esvaziar carrinho</button>
      </div>
    </>
  );
}
