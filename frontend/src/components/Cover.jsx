import { useState } from "react";

/** Capa do livro. Se a URL faltar ou a imagem não carregar (ex.: sem capa na Open Library), mostra o título. */
export default function Cover({ product, large }) {
  const [failed, setFailed] = useState(false);
  const url = product.coverImageUrl;
  const usable = url && /^https?:\/\//.test(url) && !failed;
  return (
    <div className={"cover" + (large ? " large" : "")}>
      {usable ? (
        <img
          src={large ? url.replace("-M.jpg", "-L.jpg") : url}
          alt={"Capa de " + product.title}
          loading="lazy"
          referrerPolicy="no-referrer"
          onError={() => setFailed(true)}
        />
      ) : (
        <span className="cover-fallback">{product.title}</span>
      )}
    </div>
  );
}
