import { useEffect, useState } from 'react';
import { loadConfig, type ConfigData } from './api';

const EDIT = 'https://github.com/DivineSpeed/procurement-microservices/edit/development/config-repo/produit-service.yml';

/** The value's way: Git, the Config Server, the services. Read again every 3 s. */
export function ConfigFlow() {
  const [data, setData] = useState<ConfigData>();

  useEffect(() => {
    let timer: number | undefined;
    let closed = false;
    const load = async () => {
      const next = await loadConfig().catch(() => undefined);
      if (!closed) {
        setData(next);
        timer = setTimeout(() => void load(), 3000);
      }
    };
    void load();
    return () => {
      closed = true;
      clearTimeout(timer);
    };
  }, []);

  const running = data?.instances.filter((instance) => instance.value !== null) ?? [];
  const behind = running.some((instance) => instance.value !== data?.value);

  return (
    <>
      <ol className="flow">
        <li className="card">
          <h2>1. Git</h2>
          <p className="note">
            Fichier <code>produit-service.yml</code>, propriété <code>produit.message</code>
          </p>
          <a href={EDIT} target="_blank" rel="noreferrer">
            Modifier sur GitHub
          </a>
        </li>
        <li className="card">
          <h2>2. Config Server</h2>
          <p className="note">
            {data?.commit ? (
              <>
                Commit <code>{data.commit}</code>, relu au plus toutes les 30 s
              </>
            ) : (
              'En direct'
            )}
          </p>
          {data?.value ? <p className="config-value">« {data.value} »</p> : <p className="note">Lecture…</p>}
        </li>
        <li className="card">
          <h2>3. produit-service</h2>
          <p className="note">La valeur utilisée par chaque instance</p>
          {running.map((instance) => (
            <p key={instance.name} className="config-value">
              <span className={`chip ${instance.value === data?.value ? 'ok' : 'wait'}`}>{instance.name}</span> «{' '}
              {instance.value} »
            </p>
          ))}
          {data && running.length === 0 && <p className="error">produit-service ne répond pas</p>}
        </li>
      </ol>
      {data?.value && running.length > 0 && (
        <p className={`flow-state ${behind ? 'wait' : 'ok'}`}>
          {behind
            ? 'Le Config Server a une nouvelle valeur, les services utilisent encore l’ancienne : cliquez sur Recharger.'
            : 'Les services utilisent la valeur du Config Server.'}
        </p>
      )}
    </>
  );
}
