import { useEffect, useState } from 'react';
import { startAction, useLive } from './api';
import { ActionScreen } from './ActionScreen';
import { FAILURES } from './failures';
import { CQRS } from './cqrs';
import { FEIGN } from './feign';
import { LOAD } from './load';
import { SECURITY } from './security';
import { ConfigFlow } from './ConfigFlow';
import { RESILIENCE } from './resilience';
import { ResilienceConfig } from './ResilienceConfig';
import { Monitoring } from './Monitoring';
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

  const start = async (action: string) => {
    setHiddenRun(null);
    setError(await startAction(action));
  };
  const { run } = live;
  const runView = run && run.startedAt !== hiddenRun && (
    <RunView run={run} onHide={() => setHiddenRun(run.startedAt)} />
  );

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
        <StatusStrip live={live} error={error} onBackToNormal={() => void start('retour-normal')} />
        <main>
          <h1>{screen.title}</h1>
          <p className="subtitle">{screen.subtitle}</p>
          {screen.id === 'pannes' ? (
            <ActionScreen actions={FAILURES} live={live} runView={runView} onStart={start} />
          ) : screen.id === 'charge' ? (
            <ActionScreen actions={LOAD} live={live} runView={runView} onStart={start} />
          ) : screen.id === 'feign' ? (
            <ActionScreen actions={FEIGN} live={live} runView={runView} onStart={start} />
          ) : screen.id === 'cqrs' ? (
            <ActionScreen actions={CQRS} live={live} runView={runView} onStart={start} />
          ) : screen.id === 'securite' ? (
            <ActionScreen actions={SECURITY} live={live} runView={runView} onStart={start} />
          ) : screen.id === 'config' ? (
            <>
              <ConfigFlow />
              <ActionScreen
                actions={[
                  {
                    id: 'config-recharger',
                    title: 'Recharger la configuration des services',
                    description: 'Sans redémarrer aucun service',
                    button: 'Recharger',
                  },
                ]}
                live={live}
                runView={runView}
                onStart={start}
              />
            </>
          ) : screen.id === 'resilience' ? (
            <ActionScreen
              actions={RESILIENCE}
              live={live}
              runView={runView}
              onStart={start}
              extra={<ResilienceConfig />}
            />
          ) : (
            <>
              {runView}
              {screen.id === 'surveillance' ? <Monitoring /> : <Overview state={live.state} />}
            </>
          )}
        </main>
      </div>
    </div>
  );
}
