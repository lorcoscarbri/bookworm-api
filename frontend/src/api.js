const API = "/api/v1";

export class ApiError extends Error {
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

let token = localStorage.getItem("token");
let onUnauthorized = () => {};

export const getToken = () => token;

export function setToken(value) {
  token = value;
  if (value) localStorage.setItem("token", value);
  else localStorage.removeItem("token");
}

/** Chamado quando a API responde 401 com um token salvo (expirado ou revogado). */
export const setUnauthorizedHandler = (fn) => { onUnauthorized = fn; };

export async function api(method, path, { body, headers } = {}) {
  const hdrs = { ...(headers || {}) };
  if (body !== undefined) hdrs["Content-Type"] = "application/json";
  if (token) hdrs["Authorization"] = "Bearer " + token;
  let res;
  try {
    res = await fetch(API + path, {
      method, headers: hdrs, body: body === undefined ? undefined : JSON.stringify(body),
    });
  } catch {
    throw new ApiError({ title: "Sem conexão com o servidor." }, 0);
  }
  if (res.status === 204) return null;
  const data = await res.json().catch(() => ({}));
  if (!res.ok) {
    if (res.status === 401 && token) onUnauthorized();
    throw new ApiError(data, res.status);
  }
  return data;
}
