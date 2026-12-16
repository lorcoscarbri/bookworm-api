import { createContext, useCallback, useContext, useEffect, useMemo, useState } from "react";
import { useNavigate } from "react-router-dom";
import { api, getToken, setToken, setUnauthorizedHandler } from "./api.js";

const AppContext = createContext(null);
export const useApp = () => useContext(AppContext);

export function AppProvider({ children }) {
  const navigate = useNavigate();
  const [token, setTokenState] = useState(getToken());
  const [member, setMember] = useState(null);
  const [cartCount, setCartCount] = useState(0);
  const [toasts, setToasts] = useState([]);

  const toast = useCallback((message, isError) => {
    const id = crypto.randomUUID();
    setToasts((list) => [...list, { id, message, isError }]);
    setTimeout(() => setToasts((list) => list.filter((t) => t.id !== id)), 4000);
  }, []);

  /** Envolve uma ação assíncrona: erros viram toast em vez de exceção não tratada. */
  const run = useCallback((fn) => async (...args) => {
    try {
      return await fn(...args);
    } catch (e) {
      toast(e.full || e.message, true);
    }
  }, [toast]);

  const clearSession = useCallback(() => {
    setToken(null);
    setTokenState(null);
    setMember(null);
    setCartCount(0);
  }, []);

  const refreshCart = useCallback(async () => {
    if (!getToken()) return setCartCount(0);
    try { setCartCount((await api("GET", "/cart")).itemCount); } catch { /* ignora */ }
  }, []);

  const login = useCallback(async (accessToken, loggedMember) => {
    setToken(accessToken);
    setTokenState(accessToken);
    setMember(loggedMember);
    await refreshCart();
  }, [refreshCart]);

  const logout = useCallback(async () => {
    try { await api("POST", "/auth/logout"); } catch { /* token já inválido */ }
    clearSession();
    navigate("/");
  }, [clearSession, navigate]);

  const addToCart = useCallback(async (productId, quantity = 1) => {
    if (!getToken()) return navigate("/login");
    const cart = await api("POST", "/cart/items", { body: { productId, quantity } });
    setCartCount(cart.itemCount);
    toast("Adicionado ao carrinho");
  }, [navigate, toast]);

  useEffect(() => {
    setUnauthorizedHandler(() => { clearSession(); navigate("/login"); });
  }, [clearSession, navigate]);

  // restaura a sessão salva no localStorage
  useEffect(() => {
    if (!getToken()) return;
    api("GET", "/members/me").then(setMember).then(refreshCart).catch(clearSession);
  }, [clearSession, refreshCart]);

  const value = useMemo(() => ({
    token, member, cartCount, setCartCount, toasts, toast, run, login, logout, addToCart, refreshCart,
  }), [token, member, cartCount, toasts, toast, run, login, logout, addToCart, refreshCart]);

  return <AppContext.Provider value={value}>{children}</AppContext.Provider>;
}
