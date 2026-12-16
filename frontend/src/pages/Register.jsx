import { useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import { api } from "../api.js";
import { useApp } from "../context.jsx";

export default function Register() {
  const { login, run, toast } = useApp();
  const navigate = useNavigate();
  const [form, setForm] = useState({ name: "", email: "", password: "", confirm: "" });
  const set = (key) => (e) => setForm((f) => ({ ...f, [key]: e.target.value }));

  const submit = run(async (e) => {
    e.preventDefault();
    if (form.password !== form.confirm) throw new Error("As senhas não conferem.");
    const { name, email, password } = form;
    await api("POST", "/auth/register", { body: { name, email, password } });
    const r = await api("POST", "/auth/login", { body: { email, password } });
    await login(r.accessToken, r.member);
    toast("Conta criada com sucesso!");
    navigate("/");
  });

  return (
    <>
      <h1>Criar conta</h1>
      <form className="form" onSubmit={submit}>
        <label><span>Nome</span>
          <input type="text" required maxLength={120} autoComplete="name" value={form.name} onChange={set("name")} />
        </label>
        <label><span>E-mail</span>
          <input type="email" required maxLength={160} autoComplete="username" value={form.email} onChange={set("email")} />
        </label>
        <label><span>Senha (mínimo 8 caracteres)</span>
          <input type="password" required minLength={8} maxLength={72} autoComplete="new-password" value={form.password} onChange={set("password")} />
        </label>
        <label><span>Confirmar senha</span>
          <input type="password" required minLength={8} maxLength={72} autoComplete="new-password" value={form.confirm} onChange={set("confirm")} />
        </label>
        <button className="btn" type="submit">Criar conta</button>
      </form>
      <p className="small">Já tem conta? <Link to="/login">Entrar</Link></p>
    </>
  );
}
