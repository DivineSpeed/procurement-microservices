import type { Container, Live } from './api';

/** The chips, and the containers behind each one. */
const CHIPS: { label: string; containers: string[] }[] = [
  { label: 'Gateway', containers: ['gateway-service'] },
  { label: 'Produit', containers: ['produit-service', 'produit-service-2'] },
  { label: 'Fournisseur', containers: ['fournisseur-service'] },
  { label: 'Opérateur', containers: ['operateur-service'] },
  { label: 'Facture', containers: ['facture-service'] },
  { label: 'MySQL', containers: ['achat-mysql'] },
  { label: 'Axon Server', containers: ['axonserver'] },
];

/** These containers all have a health check: no health = just started */
function isReady(container: Container): boolean {
  return container.state === 'running' && container.health === 'healthy';
}

function Chip({ label, containers }: { label: string; containers: Container[] }) {
  const ready = containers.filter(isReady).length;
  const running = containers.some((container) => container.state === 'running');
  if (ready > 0) {
    return <li className="chip ok">{ready > 1 ? `${label} ×${ready}` : label}</li>;
  }
  return running ? (
    <li className="chip wait">{label} : démarrage…</li>
  ) : (
    <li className="chip ko">{label} : arrêté</li>
  );
}

const CIRCUITS: Record<string, { text: string; tone: string }> = {
  CLOSED: { text: 'fermé', tone: 'ok' },
  OPEN: { text: 'OUVERT', tone: 'ko' },
  HALF_OPEN: { text: 'semi-ouvert', tone: 'wait' },
};

interface Props {
  live: Live;
  error: string | null;
  onBackToNormal: () => void;
}

/** Always visible, on every screen. */
export function StatusStrip({ live, error, onBackToNormal }: Props) {
  const { connected, state, run } = live;
  const circuit = state?.circuit ? CIRCUITS[state.circuit] : undefined;
  const pending = state?.pendingInvoices;

  return (
    <header className="strip">
      {!connected || !state ? (
        <p className="lost">Connexion au module de démonstration…</p>
      ) : (
        <>
          <ul className="chips" aria-label="État des services">
            {CHIPS.map((chip) => (
              <Chip
                key={chip.label}
                label={chip.label}
                containers={state.containers.filter((container) => chip.containers.includes(container.name))}
              />
            ))}
          </ul>
          <dl className="facts">
            <div>
              <dt>Circuit Breaker</dt>
              <dd className={circuit?.tone}>{circuit?.text ?? state.circuit ?? 'inconnu'}</dd>
            </div>
            <div>
              <dt>Factures en attente</dt>
              <dd className={pending ? 'wait' : undefined}>{pending ?? 'inconnu'}</dd>
            </div>
            <div>
              <dt>Panne injectée</dt>
              <dd className={state.chaos ? 'ko' : undefined}>{state.chaos || 'aucune'}</dd>
            </div>
          </dl>
        </>
      )}
      <div className="normal">
        <button type="button" className="secondary" onClick={onBackToNormal} disabled={!connected || run?.status === 'RUNNING'}>
          Retour à la normale
        </button>
        {error && (
          <p className="error" role="alert">
            {error}
          </p>
        )}
      </div>
    </header>
  );
}
