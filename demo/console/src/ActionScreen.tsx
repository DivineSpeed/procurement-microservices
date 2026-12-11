import type { ReactNode } from 'react';
import type { Live } from './api';
import { seconds, WORDS } from './RunView';

export interface Action {
  /** demo-control's action (POST /api/runs/{id}) */
  id: string;
  title: string;
  description: string;
  button?: string;
}

interface Props {
  actions: Action[];
  live: Live;
  runView: ReactNode;
  onStart: (action: string) => Promise<void>;
  /** shown under the list */
  extra?: ReactNode;
}

/** A list of actions on the left, the run on the right. */
export function ActionScreen({ actions, live, runView, onStart, extra }: Props) {
  const busy = !live.connected || live.run?.status === 'RUNNING';
  return (
    <div className="action-screen">
      <div>
        <ul className="actions">
          {actions.map((action) => {
            const result = live.results[action.title];
            return (
              <li key={action.id} className={result?.status === 'RUNNING' ? 'current' : undefined}>
                <div>
                  <p className="label">{action.title}</p>
                  <p className="detail">{action.description}</p>
                  {result && (
                    <span className={`badge ${result.status.toLowerCase()}`}>
                      {WORDS[result.status]}
                      {result.status !== 'RUNNING' && ` en ${seconds(result.ms)}`}
                    </span>
                  )}
                </div>
                <button
                  type="button"
                  className={action.button ? undefined : 'secondary'}
                  aria-label={`Lancer : ${action.title}`}
                  disabled={busy}
                  onClick={() => void onStart(action.id)}
                >
                  {action.button ?? 'Lancer'}
                </button>
              </li>
            );
          })}
        </ul>
        {extra}
      </div>
      <div>{runView || <p className="soon">Choisissez une démonstration : ses étapes s’affichent ici, en direct.</p>}</div>
    </div>
  );
}
