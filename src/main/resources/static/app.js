"use strict";

const API = "/api/v1";
const $app = document.getElementById("app");
const state = { token: localStorage.getItem("token"), member: null, cartCount: 0 };

// ------------------------------------------------------------------ utilidades
/** Cria elementos com textContent (nunca innerHTML), evitando XSS com dados da API. */
function h(tag, attrs, ...children) {
  const el = document.createElement(tag);
  for (const [k, v] of Object.entries(attrs || {})) {
    if (v == null || v === false) continue;
    if (k === "class") el.className = v;
    else if (k.startsWith("on")) el.addEventListener(k.slice(2), v);
    else if (k === "value") el.value = v;
    else el.setAttribute(k, v === true ? "" : v);
  }
  for (const c of children.flat()) {
    if (c == null || c === false) continue;
    el.append(c instanceof Node ? c : document.createTextNode(String(c)));
  }
  return el;
}

const money = (m) => m ? new Intl.NumberFormat("pt-BR", { style: "currency", currency: m.currency }).format(m.amount) : "";
const date = (d) => d ? new Date(d.length === 10 ? d + "T12:00:00" : d).toLocaleDateString("pt-BR") : "";
const dateTime = (d) => d ? new Date(d).toLocaleString("pt-BR") : "";

const STATUS = {
  PENDING_PAYMENT: "Aguardando pagamento", CONFIRMED: "Confirmado", SHIPPED: "Enviado",
  DELIVERED: "Entregue", CANCELLED: "Cancelado",
};
const FORMAT = { PAPERBACK: "Brochura", HARDCOVER: "Capa dura", EBOOK: "E-book" };

function toast(message, isError) {
  const box = document.getElementById("toast");
  const msg = h("div", { class: "msg" + (isError ? " err" : "") }, message);
  box.append(msg);
  setTimeout(() => msg.remove(), 4000);
}

class ApiError extends Error {
  constructor(problem, status) {
    super(problem.detail || problem.title || "Erro inesperado");
    this.status = status;
    this.problem = problem;
  }
  /** Mensagem com os erros por campo, quando houver. */
  get full() {
    const fields = (this.problem.errors || []).map((e) => `${e.field}: ${e.message}`);
    return fields.length ? `${this.message} ${fields.join("; ")}` : this.message;
  }
}

async function api(method, path, { body, headers } = {}) {
  const hdrs = { ...(headers || {}) };
  if (body !== undefined) hdrs["Content-Type"] = "application/json";
  if (state.token) hdrs["Authorization"] = "Bearer " + state.token;
  let res;
  try {
    res = await fetch(API + path, { method, headers: hdrs, body: body === undefined ? undefined : JSON.stringify(body) });
  } catch {
    throw new ApiError({ title: "Sem conexão com o servidor." }, 0);
  }
  if (res.status === 204) return null;
  const data = await res.json().catch(() => ({}));
  if (!res.ok) {
    if (res.status === 401 && state.token) {
      setSession(null, null); // token expirado ou revogado
      location.hash = "#/login";
    }
    throw new ApiError(data, res.status);
  }
  return data;
}

const run = (fn) => (...a) => Promise.resolve(fn(...a)).catch((e) => toast(e.full || e.message, true));

function setSession(token, member) {
  state.token = token;
  state.member = member;
  if (token) localStorage.setItem("token", token); else localStorage.removeItem("token");
  renderAuth();
  if (!token) setCartCount(0);
}

function setCartCount(n) {
  state.cartCount = n;
  const badge = document.getElementById("cart-badge");
  badge.textContent = n;
  badge.hidden = n === 0;
}

function renderAuth() {
  const box = document.getElementById("auth");
  box.replaceChildren(...(state.member
    ? [h("span", {}, state.member.name),
       h("button", { class: "btn secondary", onclick: run(logout) }, "Sair")]
    : [h("a", { href: "#/login" }, "Entrar"), h("a", { href: "#/register" }, "Cadastrar")]));
}

async function logout() {
  try { await api("POST", "/auth/logout"); } catch { /* token já inválido */ }
  setSession(null, null);
  location.hash = "#/";
}

async function refreshCartCount() {
  if (!state.token) return setCartCount(0);
  try { setCartCount((await api("GET", "/cart")).itemCount); } catch { /* ignora */ }
}

function requireLogin() {
  if (state.token) return true;
  location.hash = "#/login";
  return false;
}

/** Substitui o conteúdo da página ignorando valores vazios (ex.: `cond && h(...)` quando cond é false). */
const render = (...nodes) => $app.replaceChildren(...nodes.flat().filter((n) => n != null && n !== false));

const loading = () => render(h("p", { class: "muted" }, "Carregando…"));

// ---------------------------------------------------------------------- views
async function viewLogin() {
  const email = h("input", { type: "email", required: true, value: "maria@example.com", autocomplete: "username" });
  const password = h("input", { type: "password", required: true, value: "Senha@123", autocomplete: "current-password" });
  const form = h("form", { class: "form", onsubmit: run(async (e) => {
    e.preventDefault();
    const r = await api("POST", "/auth/login", { body: { email: email.value, password: password.value } });
    setSession(r.accessToken, r.member);
    await refreshCartCount();
    location.hash = "#/";
  }) },
    h("label", {}, h("span", {}, "E-mail"), email),
    h("label", {}, h("span", {}, "Senha"), password),
    h("button", { class: "btn", type: "submit" }, "Entrar"));
  render(h("h1", {}, "Entrar"), form,
    h("p", { class: "muted small" }, "Demo: maria@example.com / Senha@123"),
    h("p", { class: "small" }, "Ainda não tem conta? ", h("a", { href: "#/register" }, "Cadastre-se")));
}

async function viewRegister() {
  const name = h("input", { type: "text", required: true, maxlength: 120, autocomplete: "name" });
  const email = h("input", { type: "email", required: true, maxlength: 160, autocomplete: "username" });
  const password = h("input", { type: "password", required: true, minlength: 8, maxlength: 72, autocomplete: "new-password" });
  const confirm = h("input", { type: "password", required: true, minlength: 8, maxlength: 72, autocomplete: "new-password" });
  const form = h("form", { class: "form", onsubmit: run(async (e) => {
    e.preventDefault();
    if (password.value !== confirm.value) throw new Error("As senhas não conferem.");
    await api("POST", "/auth/register", { body: { name: name.value, email: email.value, password: password.value } });
    const r = await api("POST", "/auth/login", { body: { email: email.value, password: password.value } });
    setSession(r.accessToken, r.member);
    await refreshCartCount();
    toast("Conta criada com sucesso!");
    location.hash = "#/";
  }) },
    h("label", {}, h("span", {}, "Nome"), name),
    h("label", {}, h("span", {}, "E-mail"), email),
    h("label", {}, h("span", {}, "Senha (mínimo 8 caracteres)"), password),
    h("label", {}, h("span", {}, "Confirmar senha"), confirm),
    h("button", { class: "btn", type: "submit" }, "Criar conta"));
  render(h("h1", {}, "Criar conta"), form,
    h("p", { class: "small" }, "Já tem conta? ", h("a", { href: "#/login" }, "Entrar")));
}

/** Capa do livro. Se a URL faltar ou a imagem não carregar (ex.: sem capa na Open Library), mostra um quadro com o título. */
function cover(p, large) {
  const box = h("div", { class: "cover" + (large ? " large" : "") });
  const fallback = () => box.replaceChildren(h("span", { class: "cover-fallback" }, p.title));
  const url = p.coverImageUrl;
  if (!url || !/^https?:\/\//.test(url)) {
    fallback();
    return box;
  }
  const img = h("img", {
    src: large ? url.replace("-M.jpg", "-L.jpg") : url, alt: "Capa de " + p.title,
    loading: "lazy", referrerpolicy: "no-referrer", onerror: fallback,
  });
  box.append(img);
  return box;
}

function productCard(p) {
  return h("div", { class: "card" },
    h("a", { href: "#/product/" + p.id, "aria-label": p.title }, cover(p)),
    h("a", { class: "title", href: "#/product/" + p.id }, p.title),
    h("span", { class: "muted small" }, (p.authors || []).map((a) => a.name).join(", ")),
    h("span", { class: "muted small" }, [FORMAT[p.format], p.language].filter(Boolean).join(" · ")),
    h("span", { class: "price" }, money(p.price)),
    h("span", { class: "small " + (p.available ? "muted" : "error") },
      p.available ? "Entrega prevista: " + date(p.estimatedDeliveryDate) : "Indisponível"),
    h("span", { class: "spacer" }),
    h("button", { class: "btn", disabled: !p.available, onclick: run(() => addToCart(p.id)) }, "Adicionar ao carrinho"));
}

async function addToCart(productId, quantity = 1) {
  if (!requireLogin()) return;
  const cart = await api("POST", "/cart/items", { body: { productId, quantity } });
  setCartCount(cart.itemCount);
  toast("Adicionado ao carrinho");
}

async function viewCatalog(params) {
  loading();
  const [cats, brands] = await Promise.all([api("GET", "/categories"), api("GET", "/brands")]);
  const q = h("input", { type: "search", placeholder: "Buscar por título, autor ou ISBN", value: params.get("q") || "" });
  const option = (value, label, current) => h("option", { value, selected: value === current }, label);
  const category = h("select", {}, option("", "Todas as categorias", params.get("categoryId") || ""),
    cats.items.map((c) => option(c.id, c.name, params.get("categoryId"))));
  const brand = h("select", {}, option("", "Todas as marcas", params.get("brandId") || ""),
    brands.items.map((b) => option(b.id, b.name, params.get("brandId"))));
  const format = h("select", {}, option("", "Todos os formatos", params.get("format") || ""),
    Object.entries(FORMAT).map(([k, v]) => option(k, v, params.get("format"))));
  const sort = h("select", {},
    [["relevance", "Relevância"], ["best_selling", "Mais vendidos"], ["newest", "Lançamentos"],
     ["price_asc", "Menor preço"], ["price_desc", "Maior preço"]]
      .map(([v, l]) => option(v, l, params.get("sort") || "relevance")));

  const apply = (e) => {
    e && e.preventDefault();
    const next = new URLSearchParams();
    for (const [k, el] of Object.entries({ q, categoryId: category, brandId: brand, format, sort })) {
      if (el.value && !(k === "sort" && el.value === "relevance")) next.set(k, el.value);
    }
    const hash = "#/" + (next.toString() ? "?" + next : "");
    if (location.hash === hash) route(); else location.hash = hash;
  };
  [category, brand, format, sort].forEach((el) => el.addEventListener("change", apply));

  const query = new URLSearchParams(params);
  query.set("size", "12");
  const result = await api("GET", "/products?" + query);
  const page = result.page;

  const goto = (n) => { params.set("page", n); location.hash = "#/?" + params; };
  render(
    h("h1", {}, "Catálogo"),
    h("form", { class: "filters", onsubmit: apply }, q, category, brand, format, sort,
      h("button", { class: "btn", type: "submit" }, "Buscar")),
    result.items.length
      ? h("div", { class: "grid" }, result.items.map(productCard))
      : h("p", { class: "muted" }, "Nenhum livro encontrado."),
    page.totalPages > 1 && h("div", { class: "pager" },
      h("button", { class: "btn secondary", disabled: page.page === 0, onclick: () => goto(page.page - 1) }, "Anterior"),
      h("span", {}, `Página ${page.page + 1} de ${page.totalPages}`),
      h("button", { class: "btn secondary", disabled: page.page + 1 >= page.totalPages, onclick: () => goto(page.page + 1) }, "Próxima")));

  if (state.token && !params.toString()) await renderRecommendations();
}

async function renderRecommendations() {
  try {
    const r = await api("GET", "/recommendations?limit=4");
    if (r.items.length) {
      $app.append(h("h2", {}, "Recomendados para você"), h("div", { class: "grid" }, r.items.map(productCard)));
    }
  } catch { /* recomendações são opcionais */ }
}

async function viewProduct(id) {
  loading();
  const [p, rel] = await Promise.all([api("GET", "/products/" + id), api("GET", "/products/" + id + "/related?limit=4")]);
  const qty = h("input", { type: "number", min: 1, value: 1, style: "width:72px" });
  const related = [...rel.upSell, ...rel.crossSell].filter((x, i, a) => a.findIndex((y) => y.id === x.id) === i);
  render(
    h("p", {}, h("a", { href: "#/" }, "← Voltar ao catálogo")),
    h("h1", {}, p.title),
    h("div", { class: "box detail" },
      cover(p, true),
      h("div", {},
      h("p", { class: "muted" }, (p.authors || []).map((a) => a.name).join(", ") + (p.brand ? " · " + p.brand.name : "")),
      h("p", {}, p.description || p.shortDescription),
      h("p", { class: "small muted" }, [FORMAT[p.format], p.language, p.isbn && "ISBN " + p.isbn,
        p.averageRating != null && "Nota " + p.averageRating].filter(Boolean).join(" · ")),
      h("p", { class: "price" }, money(p.price)),
      h("p", { class: "small " + (p.available ? "muted" : "error") },
        p.available ? `Entrega prevista: ${date(p.estimatedDeliveryDate)} · ${p.stockQuantity} em estoque` : "Indisponível"),
      h("div", { class: "row" }, qty,
        h("button", { class: "btn", disabled: !p.available, onclick: run(() => addToCart(p.id, Number(qty.value) || 1)) },
          "Adicionar ao carrinho")))),
    related.length > 0 && [h("h2", {}, "Livros relacionados"), h("div", { class: "grid" }, related.map(productCard))]);
}

async function viewCart() {
  if (!requireLogin()) return;
  loading();
  const cart = await api("GET", "/cart");
  setCartCount(cart.itemCount);
  if (!cart.items.length) {
    return render(h("h1", {}, "Carrinho"), h("p", { class: "muted" }, "Seu carrinho está vazio. "),
      h("a", { href: "#/" }, "Ver catálogo"));
  }
  const changeQty = run(async (item, value) => {
    const n = Number(value);
    if (!Number.isInteger(n) || n < 1) return viewCart();
    await api("PATCH", "/cart/items/" + item.id, { body: { quantity: n } });
    await viewCart();
  });
  const remove = run(async (item) => { await api("DELETE", "/cart/items/" + item.id); await viewCart(); });
  const clear = run(async () => { await api("DELETE", "/cart"); await viewCart(); });

  render(
    h("h1", {}, "Carrinho"),
    h("table", {},
      h("thead", {}, h("tr", {}, h("th", {}, "Livro"), h("th", { class: "num" }, "Preço"), h("th", {}, "Qtd."),
        h("th", { class: "num" }, "Subtotal"), h("th", {}))),
      h("tbody", {}, cart.items.map((i) => h("tr", {},
        h("td", {}, h("a", { href: "#/product/" + i.product.id }, i.product.title)),
        h("td", { class: "num" }, money(i.unitPrice)),
        h("td", {}, h("input", { type: "number", min: 1, value: i.quantity, onchange: (e) => changeQty(i, e.target.value) })),
        h("td", { class: "num" }, money(i.subtotal)),
        h("td", { class: "num" }, h("button", { class: "btn link", onclick: () => remove(i) }, "Remover")))))),
    h("p", { class: "num", style: "text-align:right" }, h("strong", {}, "Subtotal: " + money(cart.subtotal))),
    h("div", { class: "actions" },
      h("a", { class: "btn", href: "#/checkout" }, "Finalizar compra"),
      h("button", { class: "btn secondary", onclick: clear }, "Esvaziar carrinho")));
}

async function viewCheckout() {
  if (!requireLogin()) return;
  loading();
  const [cart, addresses, points] = await Promise.all([
    api("GET", "/cart"), api("GET", "/addresses"), api("GET", "/members/me/gift-points")]);
  if (!cart.items.length) { location.hash = "#/cart"; return; }

  const addressSelect = h("select", {},
    addresses.items.map((a) => h("option", { value: a.id },
      `${a.firstName} ${a.lastName} — ${a.line1}, ${a.city}/${a.state}`)),
    h("option", { value: "new" }, "+ Novo endereço"));
  const field = (name, label, extra = {}) => ({ name, el: h("input", { required: !extra.optional, ...extra }), label });
  const newFields = [
    field("firstName", "Nome"), field("lastName", "Sobrenome"), field("line1", "Endereço"),
    field("line2", "Complemento", { optional: true }), field("city", "Cidade"), field("state", "Estado"),
    field("postalCode", "CEP"), field("country", "País (2 letras)", { value: "BR", maxlength: 2 }),
    field("phone", "Telefone"),
  ];
  const saveAddress = h("input", { type: "checkbox", checked: true });
  const newBox = h("fieldset", { hidden: true },
    newFields.map((f) => h("label", {}, h("span", {}, f.label), f.el)),
    h("label", { class: "check" }, saveAddress, h("span", {}, "Salvar este endereço")));
  const toggle = () => {
    const isNew = addressSelect.value === "new";
    newBox.hidden = !isNew;
    newFields.forEach((f) => (f.el.disabled = !isNew));
  };
  addressSelect.addEventListener("change", toggle);
  if (!addresses.items.length) addressSelect.value = "new";
  toggle();

  const coupon = h("input", { placeholder: "Cupom (ex.: BOOK10)" });
  const pts = h("input", { type: "number", min: 0, max: points.balance, value: 0, style: "width:100px" });
  const totals = h("dl", { class: "totals" });

  const body = () => {
    const b = { couponCode: coupon.value.trim() || undefined, giftPointsToRedeem: Number(pts.value) || 0 };
    if (addressSelect.value === "new") {
      b.shippingAddress = Object.fromEntries(newFields.map((f) => [f.name, f.el.value.trim() || undefined]));
      b.saveAddress = saveAddress.checked;
    } else {
      b.shippingAddressId = addressSelect.value;
    }
    return b;
  };

  const row = (label, value, cls) => h("div", { class: cls }, h("dt", {}, label), h("dd", { style: "margin:0" }, value));
  const quote = async () => {
    try {
      const t = await api("POST", "/checkout/quote", {
        body: { couponCode: coupon.value.trim() || undefined, giftPointsToRedeem: Number(pts.value) || 0,
                shippingAddressId: addressSelect.value === "new" ? undefined : addressSelect.value } });
      totals.replaceChildren(
        row("Itens", money(t.itemsTotal)), row("Imposto", money(t.tax)), row("Frete", money(t.deliveryCharges)),
        t.couponDiscount.amount > 0 && row("Cupom", "− " + money(t.couponDiscount), "discount"),
        t.giftPointsDiscount.amount > 0 && row("Pontos", "− " + money(t.giftPointsDiscount), "discount"),
        row("Total", money(t.grandTotal), "grand"));
    } catch (e) {
      totals.replaceChildren(h("p", { class: "error" }, e.full || e.message));
    }
  };
  [coupon, pts, addressSelect].forEach((el) => el.addEventListener("change", quote));

  const place = run(async (e) => {
    e.preventDefault();
    const order = await api("POST", "/orders", { body: body() });
    setCartCount(0);
    location.hash = "#/pay/" + order.id;
  });

  render(
    h("h1", {}, "Finalizar compra"),
    h("form", { class: "cols", onsubmit: place },
      h("div", { class: "form" },
        h("label", {}, h("span", {}, "Endereço de entrega"), addressSelect), newBox,
        h("label", {}, h("span", {}, "Cupom de desconto"), coupon),
        h("label", {}, h("span", {}, `Pontos de presente (saldo: ${points.balance} · 1 ponto = ${money(points.pointValue)})`), pts)),
      h("div", {}, h("div", { class: "box" }, h("strong", {}, `${cart.itemCount} item(ns)`), totals),
        h("div", { class: "actions" }, h("button", { class: "btn", type: "submit" }, "Confirmar pedido")))));
  await quote();
}

async function viewPay(orderId) {
  if (!requireLogin()) return;
  loading();
  const [order, methods] = await Promise.all([api("GET", "/orders/" + orderId), api("GET", "/payment-methods")]);
  if (order.status !== "PENDING_PAYMENT") { location.hash = "#/order/" + orderId; return; }

  const method = h("select", {}, methods.items.filter((m) => m.enabled).map((m) => h("option", { value: m.code }, m.name)));
  const num = h("input", { inputmode: "numeric", placeholder: "4111111111111111", autocomplete: "cc-number", value: "4111111111111111" });
  const holder = h("input", { autocomplete: "cc-name", value: state.member ? state.member.name : "" });
  const cvv = h("input", { inputmode: "numeric", maxlength: 4, autocomplete: "cc-csc", value: "123", style: "width:90px" });
  const expiry = h("input", { placeholder: "MM/AAAA", maxlength: 7, autocomplete: "cc-exp", value: "12/2029", style: "width:110px" });
  const upi = h("input", { placeholder: "usuario@banco" });
  const cardBox = h("fieldset", {},
    h("label", {}, h("span", {}, "Número do cartão"), num),
    h("label", {}, h("span", {}, "Nome no cartão"), holder),
    h("div", { class: "row" }, h("label", {}, h("span", {}, "Validade"), expiry), h("label", {}, h("span", {}, "CVV"), cvv)));
  const upiBox = h("fieldset", { hidden: true }, h("label", {}, h("span", {}, "UPI ID"), upi));
  const walletBox = h("fieldset", { hidden: true }, h("p", { class: "muted" }, "O valor será cobrado da sua carteira."));
  const sync = () => {
    cardBox.hidden = !["CREDIT_CARD", "DEBIT_CARD"].includes(method.value);
    upiBox.hidden = method.value !== "UPI";
    walletBox.hidden = method.value !== "WALLET";
  };
  method.addEventListener("change", sync);
  sync();

  // uma chave por pedido: reenviar o formulário não cobra duas vezes
  const key = "idem-" + orderId;
  if (!sessionStorage.getItem(key)) sessionStorage.setItem(key, crypto.randomUUID());

  const submit = h("button", { class: "btn", type: "submit" }, `Pagar ${money(order.totals.grandTotal)}`);
  const pay = run(async (e) => {
    e.preventDefault();
    const m = method.value;
    const body = { method: m };
    if (m === "CREDIT_CARD" || m === "DEBIT_CARD") {
      Object.assign(body, { cardNumber: num.value.replace(/\s/g, ""), nameOnCard: holder.value, cvv: cvv.value, expiry: expiry.value });
    } else if (m === "UPI") {
      body.upiId = upi.value;
    }
    submit.disabled = true;
    try {
      await api("POST", `/orders/${orderId}/payments`, { body, headers: { "Idempotency-Key": sessionStorage.getItem(key) } });
      sessionStorage.removeItem(key);
      location.hash = "#/order/" + orderId + "?paid=1";
    } catch (err) {
      if (err.status === 402) sessionStorage.setItem(key, crypto.randomUUID()); // nova tentativa = nova chave
      throw err;
    } finally {
      submit.disabled = false;
    }
  });

  render(
    h("h1", {}, "Pagamento"),
    h("p", { class: "muted" }, "Pedido ", h("a", { href: "#/order/" + order.id }, "#" + order.id.slice(0, 8)),
      " · Cartões terminados em 0002 são recusados (simulação)."),
    h("form", { class: "form", onsubmit: pay },
      h("label", {}, h("span", {}, "Forma de pagamento"), method), cardBox, upiBox, walletBox, submit));
}

async function viewOrder(id, params) {
  if (!requireLogin()) return;
  loading();
  const o = await api("GET", "/orders/" + id);
  const cancel = run(async () => {
    if (!confirm("Cancelar este pedido?")) return;
    await api("POST", `/orders/${id}/cancel`, { body: {} });
    toast("Pedido cancelado");
    await viewOrder(id, new URLSearchParams());
  });
  const t = o.totals;
  render(
    h("p", {}, h("a", { href: "#/orders" }, "← Meus pedidos")),
    params.get("paid") && h("div", { class: "banner ok" }, "Pagamento aprovado! Sua compra foi realizada com sucesso."),
    h("h1", {}, "Pedido #" + o.id.slice(0, 8), " ", h("span", { class: "status " + o.status }, STATUS[o.status])),
    h("p", { class: "muted" }, "Realizado em " + dateTime(o.createdAt) +
      (o.estimatedDeliveryDate ? " · Entrega prevista: " + date(o.estimatedDeliveryDate) : "")),
    h("table", {},
      h("thead", {}, h("tr", {}, h("th", {}, "Livro"), h("th", {}, "Qtd."), h("th", { class: "num" }, "Subtotal"))),
      h("tbody", {}, o.items.map((i) => h("tr", {}, h("td", {}, i.product.title), h("td", {}, i.quantity),
        h("td", { class: "num" }, money(i.subtotal)))))),
    h("div", { class: "cols", style: "margin-top:16px" },
      h("div", { class: "box" },
        h("strong", {}, "Entrega"),
        h("p", {}, `${o.shippingAddress.firstName} ${o.shippingAddress.lastName}`, h("br"),
          `${o.shippingAddress.line1}${o.shippingAddress.line2 ? ", " + o.shippingAddress.line2 : ""}`, h("br"),
          `${o.shippingAddress.city}/${o.shippingAddress.state} · ${o.shippingAddress.postalCode}`),
        o.payment && h("p", { class: "muted small" }, `Pagamento: ${o.payment.method} ${o.payment.maskedInstrument || ""} · ${o.payment.status}`)),
      h("dl", { class: "totals box" },
        h("div", {}, h("dt", {}, "Itens"), h("dd", { style: "margin:0" }, money(t.itemsTotal))),
        h("div", {}, h("dt", {}, "Imposto"), h("dd", { style: "margin:0" }, money(t.tax))),
        h("div", {}, h("dt", {}, "Frete"), h("dd", { style: "margin:0" }, money(t.deliveryCharges))),
        t.discount.amount > 0 && h("div", { class: "discount" }, h("dt", {}, "Descontos"), h("dd", { style: "margin:0" }, "− " + money(t.discount))),
        h("div", { class: "grand" }, h("dt", {}, "Total"), h("dd", { style: "margin:0" }, money(t.grandTotal))))),
    h("div", { class: "actions" },
      o.status === "PENDING_PAYMENT" && h("a", { class: "btn", href: "#/pay/" + o.id }, "Pagar agora"),
      o.cancellable && h("button", { class: "btn danger", onclick: cancel }, "Cancelar pedido"),
      h("button", { class: "btn secondary", onclick: run(() => reorder(o.id)) }, "Comprar novamente")),
    o.cancellable && h("p", { class: "muted small" }, "Cancelamento permitido até " + dateTime(o.cancellableUntil) + "."),
    o.status === "CANCELLED" && h("p", { class: "muted small" }, "Cancelado em " + dateTime(o.cancelledAt) + "."));
}

async function reorder(orderId) {
  const cart = await api("POST", `/orders/${orderId}/reorder`);
  setCartCount(cart.itemCount);
  toast("Itens adicionados ao carrinho");
  location.hash = "#/cart";
}

async function viewOrders(params) {
  if (!requireLogin()) return;
  loading();
  const page = Number(params.get("page") || 0);
  const r = await api("GET", `/orders?size=10&page=${page}`);
  render(
    h("h1", {}, "Meus pedidos"),
    r.items.length
      ? h("table", {},
          h("thead", {}, h("tr", {}, h("th", {}, "Pedido"), h("th", {}, "Data"), h("th", {}, "Status"),
            h("th", { class: "num" }, "Total"), h("th", {}))),
          h("tbody", {}, r.items.map((o) => h("tr", {},
            h("td", {}, h("a", { href: "#/order/" + o.id }, "#" + o.id.slice(0, 8))),
            h("td", {}, dateTime(o.createdAt)),
            h("td", {}, h("span", { class: "status " + o.status }, STATUS[o.status])),
            h("td", { class: "num" }, money(o.totals.grandTotal)),
            h("td", { class: "num" }, h("button", { class: "btn link", onclick: run(() => reorder(o.id)) }, "Comprar novamente"))))))
      : h("p", { class: "muted" }, "Você ainda não fez pedidos."),
    r.page.totalPages > 1 && h("div", { class: "pager" },
      h("button", { class: "btn secondary", disabled: page === 0, onclick: () => (location.hash = "#/orders?page=" + (page - 1)) }, "Anterior"),
      h("span", {}, `Página ${page + 1} de ${r.page.totalPages}`),
      h("button", { class: "btn secondary", disabled: page + 1 >= r.page.totalPages, onclick: () => (location.hash = "#/orders?page=" + (page + 1)) }, "Próxima")));
}

// --------------------------------------------------------------------- router
async function route() {
  const [path, query = ""] = location.hash.slice(1).split("?");
  const params = new URLSearchParams(query);
  const parts = path.split("/").filter(Boolean);
  document.querySelectorAll("nav a").forEach((a) => {
    const r = a.dataset.route;
    a.classList.toggle("active", r === (parts[0] === "orders" || parts[0] === "order" ? "orders"
      : parts[0] === "cart" || parts[0] === "checkout" || parts[0] === "pay" ? "cart" : "catalog"));
  });
  try {
    switch (parts[0]) {
      case "login": return await viewLogin();
      case "register": return await viewRegister();
      case "product": return await viewProduct(parts[1]);
      case "cart": return await viewCart();
      case "checkout": return await viewCheckout();
      case "pay": return await viewPay(parts[1]);
      case "order": return await viewOrder(parts[1], params);
      case "orders": return await viewOrders(params);
      default: return await viewCatalog(params);
    }
  } catch (e) {
    render(h("div", { class: "banner danger" }, e.full || e.message),
      h("a", { href: "#/" }, "Voltar ao catálogo"));
  }
}

async function init() {
  renderAuth();
  if (state.token) {
    try {
      state.member = await api("GET", "/members/me");
      renderAuth();
      await refreshCartCount();
    } catch { setSession(null, null); }
  }
  window.addEventListener("hashchange", route);
  route();
}

init();
