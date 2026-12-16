import { Link, NavLink, Route, Routes, useLocation } from "react-router-dom";
import { useApp } from "./context.jsx";
import Catalog from "./pages/Catalog.jsx";
import Product from "./pages/Product.jsx";
import Cart from "./pages/Cart.jsx";
import Checkout from "./pages/Checkout.jsx";
import Pay from "./pages/Pay.jsx";
import Order from "./pages/Order.jsx";
import Orders from "./pages/Orders.jsx";
import Login from "./pages/Login.jsx";
import Register from "./pages/Register.jsx";

const CART_ROUTES = ["/cart", "/checkout", "/pay"];
const ORDER_ROUTES = ["/orders", "/order"];

export default function App() {
  const { member, cartCount, logout, run, toasts } = useApp();
  const { pathname } = useLocation();
  const inSection = (prefixes) => prefixes.some((p) => pathname === p || pathname.startsWith(p + "/"));
  const navClass = (active) => (active ? "active" : undefined);

  return (
    <>
      <header className="topbar">
        <div className="wrap bar">
          <Link className="brand" to="/">Book Worm</Link>
          <nav>
            <NavLink to="/" end className={navClass(!inSection([...CART_ROUTES, ...ORDER_ROUTES]) && pathname !== "/login" && pathname !== "/register")}>
              Catálogo
            </NavLink>
            <NavLink to="/orders" className={navClass(inSection(ORDER_ROUTES))}>Pedidos</NavLink>
            <NavLink to="/cart" className={navClass(inSection(CART_ROUTES))}>
              Carrinho {cartCount > 0 && <span className="badge">{cartCount}</span>}
            </NavLink>
          </nav>
          <div className="auth">
            {member ? (
              <>
                <span>{member.name}</span>
                <button className="btn secondary" onClick={run(logout)}>Sair</button>
              </>
            ) : (
              <>
                <Link to="/login">Entrar</Link>
                <Link to="/register">Cadastrar</Link>
              </>
            )}
          </div>
        </div>
      </header>

      <main className="wrap">
        <Routes>
          <Route path="/" element={<Catalog />} />
          <Route path="/product/:id" element={<Product />} />
          <Route path="/cart" element={<Cart />} />
          <Route path="/checkout" element={<Checkout />} />
          <Route path="/pay/:orderId" element={<Pay />} />
          <Route path="/order/:id" element={<Order />} />
          <Route path="/orders" element={<Orders />} />
          <Route path="/login" element={<Login />} />
          <Route path="/register" element={<Register />} />
          <Route path="*" element={<Catalog />} />
        </Routes>
      </main>

      <div id="toast" role="status" aria-live="polite">
        {toasts.map((t) => <div key={t.id} className={"msg" + (t.isError ? " err" : "")}>{t.message}</div>)}
      </div>
    </>
  );
}
