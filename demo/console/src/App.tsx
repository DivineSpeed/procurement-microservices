import { useEffect, useState } from 'react';
import { startAction, useLive } from './api';
import { Overview } from './Overview';
import { RunView } from './RunView';
import { SCREENS, type Screen } from './screens';
import { StatusStrip } from './StatusStrip';

/** The screen named by the URL hash (#pannes...), so that a reload stays on the same screen. */
function currentScreen(): Screen {
  return SCREENS.find((screen) => `#${screen.id}` === location.hash) ?? SCREENS[0];
}

export function App() {
  const live = useLive();
  const [screen, setScreen] = useState(currentScreen);
  const [error, setError] = useState<string | null>(null);
  // startedAt, not the id: ids start again at 1 when the module restarts
  const [hiddenRun, setHiddenRun] = useState<string | null>(null);

  useEffect(() => {
    const onHashChange = () => setScreen(currentScreen());
    addEventListener('hashchange', onHashChange);
    return () => removeEventListener('hashchange', onHashChange);
  }, []);

  const backToNormal = async () => setError(await startAction('retour-normal'));
  const { run } = live;

  return (
    <div className="layout">
      <nav className="sidebar" aria-label="Démonstrations">
        <p className="brand">
          Achat <span>Centre de démonstration</span>
        </p>
        {SCREENS.map((item) => (
          <a key={item.id} href={`#${item.id}`} aria-current={item.id === screen.id ? 'page' : undefined}>
            {item.label}
          </a>
        ))}
      </nav>
      <div className="content">
        <StatusStrip live={live} error={error} onBackToNormal={backToNormal} />
        <main>
          <h1>{screen.title}</h1>
          <p className="subtitle">{screen.subtitle}</p>
          {run && run.startedAt !== hiddenRun && <RunView run={run} onHide={() => setHiddenRun(run.startedAt)} />}
          {screen.id === 'systeme' ? (
            <Overview state={live.state} />
          ) : (
            <p className="soon">Écran en cours de construction.</p>
          )}
        </main>
      </div>
    </div>
  );
}
