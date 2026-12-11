import { useCallback, useEffect, useState, type ReactNode } from 'react';
import { loadOverview, type Container, type Database, type EurekaService, type LiveState, type OverviewData, type Part, type Route } from './api';

/** Swagger is opened straight on each service's port (published on this PC only) */
const SWAGGER_PORTS: Record<string, number> = {
  'produit-service': 8091,
  'fournisseur-service': 8092,
  'operateur-service': 8093,
  'facture-service': 8094,
};

interface CardProps {
  title: string;
  note: string;
  action?: ReactNode;
  children: ReactNode;
}

function Card({ title, note, action, children }: CardProps) {
  return (
    <section className="card">
      <div className="card-head">
        <h2>{title}</h2>
        {action}
      </div>
      <p className="note">{note}</p>
      <div className="scroll">{children}</div>
    </section>
  );
}

function Services({ services }: { services: EurekaService[] | null }) {
  if (!services) {
    return <p className="error">Eureka ne répond pas</p>;
  }
  return (
    <table>
      <thead>
        <tr>
          <th>Service</th>
          <th>Instances</th>
          <th>Documentation</th>
        </tr>
      </thead>
      <tbody>
        {services.map((service) => {
          const swagger = SWAGGER_PORTS[service.name];
          return (
            <tr key={service.name}>
              <td>{service.name}</td>
              <td>
                {service.instances.map((instance) => (
                  <span key={instance.id} className={`chip ${instance.status === 'UP' ? 'ok' : 'ko'}`}>
                    {instance.status} :{instance.port}
                  </span>
                ))}
              </td>
              <td>
                {swagger && (
                  <a href={`http://localhost:${swagger}/swagger-ui/index.html`} target="_blank" rel="noreferrer">
                    Swagger
                  </a>
                )}
              </td>
            </tr>
          );
        })}
      </tbody>
    </table>
  );
}

function Routes({ routes }: { routes: Route[] }) {
  return (
    <table>
      <thead>
        <tr>
          <th>Chemin public</th>
          <th>Microservice</th>
        </tr>
      </thead>
      <tbody>
        {/* the "forward:" route is the Gateway's own readiness check, not a microservice */}
        {routes
          .filter((route) => route.uri.startsWith('lb://'))
          .map((route) => (
            <tr key={route.id}>
              <td>
                {route.paths.map((path) => (
                  <code key={path}>{path}</code>
                ))}
              </td>
              <td>{route.uri}</td>
            </tr>
          ))}
      </tbody>
    </table>
  );
}

function Databases({ databases }: { databases: Database[] }) {
  return (
    <table>
      <thead>
        <tr>
          <th>Base</th>
          <th>Utilisateur</th>
          <th>Contenu</th>
          <th>Accès aux 3 autres bases</th>
        </tr>
      </thead>
      <tbody>
        {databases.map((database) => (
          <tr key={database.name}>
            <td>{database.name}</td>
            <td>{database.user}</td>
            <td>
              {Object.entries(database.rows)
                .map(([table, count]) => `${table} : ${count}`)
                .join(', ')}
            </td>
            <td>
              {database.isolated ? (
                <span className="chip ok">refusé</span>
              ) : (
                <span className="chip ko">
                  {database.notRefused.length > 0 ? `non refusé : ${database.notRefused.join(', ')}` : 'non vérifié'}
                </span>
              )}
            </td>
          </tr>
        ))}
      </tbody>
    </table>
  );
}

function containerTone(container: Container): 'ok' | 'wait' | 'ko' {
  if (container.state !== 'running' || container.health === 'unhealthy') {
    return 'ko';
  }
  // no health: a monitoring container without a health check, or another one just started
  const noCheck = ['zipkin', 'prometheus', 'grafana'].includes(container.name);
  return container.health === 'healthy' || (container.health === '' && noCheck) ? 'ok' : 'wait';
}

const TONE_WORDS = { ok: '', wait: ' : démarrage…', ko: ' : arrêté' };

function Containers({ containers }: { containers: Container[] }) {
  return (
    <ul className="chips">
      {containers.map((container) => {
        const tone = containerTone(container);
        const word = container.health === 'unhealthy' ? ' : en erreur' : TONE_WORDS[tone];
        return (
          <li key={container.name} className={`chip ${tone}`}>
            {container.name + word}
          </li>
        );
      })}
    </ul>
  );
}

/** What was read, or the reason it could not be, or a loading message */
function PartView<T>({ part, children }: { part: Part<T> | undefined; children: (data: T) => ReactNode }) {
  if (!part) {
    return <p className="note">Lecture…</p>;
  }
  return part.data === null ? <p className="error">{part.error}</p> : children(part.data);
}

/** Services and containers are live; routes and databases are read when the screen opens, or on demand. */
export function Overview({ state }: { state: LiveState | null }) {
  const [data, setData] = useState<OverviewData>();
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);

  const load = useCallback(async () => {
    setLoading(true);
    try {
      setData(await loadOverview());
      setError(null);
    } catch (e) {
      setError(e instanceof Error ? e.message : String(e));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  return (
    <>
      {error && (
        <p className="error" role="alert">
          {error}
        </p>
      )}
      <div className="cards">
        <Card title="Microservices" note="Enregistrés dans Eureka Server, en direct">
          {state ? <Services services={state.services} /> : <p className="note">Lecture…</p>}
        </Card>
        <Card title="Routes de la Gateway" note="Le seul point d’entrée ; lb:// = instance choisie grâce à Eureka">
          <PartView part={data?.routes}>{(routes) => <Routes routes={routes} />}</PartView>
        </Card>
        <Card
          title="Une base de données par microservice"
          note="Chaque utilisateur MySQL n’accède qu’à sa propre base"
          action={
            <button type="button" className="secondary" onClick={() => void load()} disabled={loading}>
              {loading ? 'Lecture…' : 'Actualiser'}
            </button>
          }
        >
          <PartView part={data?.databases}>{(databases) => <Databases databases={databases} />}</PartView>
        </Card>
        <Card title="Conteneurs Docker" note="Tout le système, en direct">
          {state ? <Containers containers={state.containers} /> : <p className="note">Lecture…</p>}
        </Card>
      </div>
    </>
  );
}
