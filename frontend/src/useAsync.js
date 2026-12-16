import { useEffect, useState } from "react";

/**
 * Executa `fn` (que devolve uma Promise) quando `deps` mudam. Mantém o dado anterior enquanto recarrega,
 * então listas não "piscam". `reload()` repete a chamada.
 */
export function useAsync(fn, deps) {
  const [state, setState] = useState({ data: null, error: null, loading: true });
  const [tick, setTick] = useState(0);

  useEffect(() => {
    let cancelled = false;
    setState((s) => ({ ...s, loading: true, error: null }));
    Promise.resolve()
      .then(fn)
      .then(
        (data) => { if (!cancelled) setState({ data, error: null, loading: false }); },
        (error) => { if (!cancelled) setState({ data: null, error, loading: false }); },
      );
    return () => { cancelled = true; };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [...deps, tick]);

  return { ...state, reload: () => setTick((t) => t + 1) };
}
