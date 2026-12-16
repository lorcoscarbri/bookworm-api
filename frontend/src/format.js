export const money = (m) =>
  m ? new Intl.NumberFormat("pt-BR", { style: "currency", currency: m.currency }).format(m.amount) : "";

export const date = (d) =>
  d ? new Date(d.length === 10 ? d + "T12:00:00" : d).toLocaleDateString("pt-BR") : "";

export const dateTime = (d) => (d ? new Date(d).toLocaleString("pt-BR") : "");

export const STATUS = {
  PENDING_PAYMENT: "Aguardando pagamento",
  CONFIRMED: "Confirmado",
  SHIPPED: "Enviado",
  DELIVERED: "Entregue",
  CANCELLED: "Cancelado",
};

export const FORMAT = { PAPERBACK: "Brochura", HARDCOVER: "Capa dura", EBOOK: "E-book" };
