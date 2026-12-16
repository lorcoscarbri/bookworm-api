/** Estado de carregamento/erro padrão das páginas; devolve `null` quando já há dado para mostrar. */
export default function AsyncState({ loading, error, data }) {
  if (error) {
    return (
      <div className="banner danger">{error.full || error.message}</div>
    );
  }
  if (loading && !data) return <p className="muted">Carregando…</p>;
  return null;
}
