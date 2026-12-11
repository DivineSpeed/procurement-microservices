import { useEffect, useState } from 'react';
import { loadMonitoring, type MonitoringData } from './api';

const DASHBOARDS = [
  { uid: 'achat-overview', title: 'Vue d’ensemble des microservices', shows: 'requêtes, erreurs, temps de réponse' },
  { uid: 'achat-resilience', title: 'Resilience4j', shows: 'circuits, nouveaux essais, requêtes refusées' },
  { uid: 'achat-gateway', title: 'Gateway', shows: 'trafic de chaque route' },
  { uid: 'achat-cqrs', title: 'CQRS et Axon', shows: 'commandes, événements, requêtes' },
  { uid: 'achat-jvm', title: 'JVM', shows: 'mémoire et processeur de chaque service' },
];

const TOOLS = [
  { url: 'http://localhost:9090/targets', title: 'Prometheus', shows: 'les cibles et leurs mesures' },
  { url: 'http://localhost:8761', title: 'Eureka', shows: 'les services enregistrés' },
  { url: 'http://localhost:9411', title: 'Zipkin', shows: 'les traces des requêtes' },
  { url: 'http://localhost:8024', title: 'Axon Server', shows: 'les événements (CQRS)' },
];

function Links({ links }: { links: { url: string; title: string; shows: string }[] }) {
  return (
    <ul className="links">
      {links.map((link) => (
        <li key={link.url}>
          <a href={link.url} target="_blank" rel="noreferrer">
            {link.title}
          </a>
          <span className="detail"> : {link.shows}</span>
        </li>
      ))}
    </ul>
  );
}

/** What Prometheus monitors (read again every 5 s), and the way to each tool. */
export function Monitoring() {
  const [data, setData] = useState<MonitoringData>();

  useEffect(() => {
    let timer: number | undefined;
    let closed = false;
    const load = async () => {
      const next = await loadMonitoring().catch(() => ({ targets: null }));
      if (!closed) {
        setData(next);
        timer = setTimeout(() => void load(), 5000);
      }
    };
    void load();
    return () => {
      closed = true;
      clearTimeout(timer);
    };
  }, []);

  const targets = data?.targets;
  const up = targets?.filter((target) => target.up).length ?? 0;

  return (
    <div className="cards">
      <section className="card">
        <div className="card-head">
          <h2>Prometheus</h2>
          {targets && targets.length > 0 && (
            <span className={`badge ${up === targets.length ? 'pass' : 'fail'}`}>
              {up} sur {targets.length} en service
            </span>
          )}
        </div>
        <p className="note">Lit les mesures (Micrometer) de chaque service toutes les 5 s ; il les trouve grâce à Eureka</p>
        {!data ? (
          <p className="note">Lecture…</p>
        ) : !targets ? (
          <p className="error">Prometheus ne répond pas</p>
        ) : (
          <table>
            <tbody>
              {targets.map((target) => (
                <tr key={`${target.name}:${target.port}`}>
                  <td>{target.name}</td>
                  <td>{target.port}</td>
                  <td>
                    <span className={`chip ${target.up ? 'ok' : 'ko'}`}>{target.up ? 'UP' : 'DOWN'}</span>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </section>
      <div className="stack">
        <section className="card">
          <h2>Grafana</h2>
          <p className="note">Les tableaux de bord, à partir des mesures de Prometheus</p>
          <Links links={DASHBOARDS.map(({ uid, ...rest }) => ({ ...rest, url: `http://localhost:3000/d/${uid}` }))} />
        </section>
        <section className="card">
          <h2>Les autres outils</h2>
          <p className="note">Chacun s’ouvre dans un nouvel onglet</p>
          <Links links={TOOLS} />
        </section>
      </div>
    </div>
  );
}
