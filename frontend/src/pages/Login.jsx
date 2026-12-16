import { useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import { api } from "../api.js";
import { useApp } from "../context.jsx";

export default function Login() {
  const { login, run } = useApp();
  const navigate = useNavigate();
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");

  const submit = run(async (e) => {
    e.preventDefault();
    const r = await api("POST", "/auth/login", { body: { email, password } });
    await login(r.accessToken, r.member);
    navigate("/");
  });

  return (
    <>
      <h1>Entrar</h1>
      <form className="form" onSubmit={submit}>
        <label><span>E-mail</span>
          <input type="email" required autoComplete="username" value={email} onChange={(e) => setEmail(e.target.value)} />
        </label>
        <label><span>Senha</span>
          <input type="password" required autoComplete="current-password" value={password} onChange={(e) => setPassword(e.target.value)} />
        </label>
        <button className="btn" type="submit">Entrar</button>
      </form>
      <p className="small">Ainda não tem conta? <Link to="/register">Cadastre-se</Link></p>
    </>
  );
}
