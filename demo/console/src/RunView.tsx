import { Waterfall } from './Waterfall';
import { partsOf, totalMs, type Phase, type Run, type Status, type Step } from './api';

export const WORDS: Record<Status, string> = { RUNNING: 'en cours', PASS: 'réussi', FAIL: 'échec' };
const MARKS: Record<Status, string> = { RUNNING: '', PASS: '✓', FAIL: '✗' };
const PHASES: Record<Phase, string> = {
  AVANT: 'Avant',
  DEMO: 'Démonstration',
  PANNE: 'Panne',
  REACTION: 'Réaction',
  RETOUR: 'Retour à la normale',
};

export function seconds(ms: number): string {
  return ms < 1000 ? `${ms} ms` : `${(ms / 1000).toLocaleString('fr-FR', { maximumFractionDigits: 1 })} s`;
}

/** One quantity per thing (requests per instance): one colour, the value written next to its bar */
function Bars({ bars }: { bars: Step['bars'] }) {
  const max = Math.max(1, ...bars.map((bar) => bar.value));
  return (
    <dl className="bars">
      {bars.map((bar) => (
        <div key={bar.label} title={`${bar.label} : ${bar.value}`}>
          <dt>{bar.label}</dt>
          <dd>
            <span className="bar" style={{ width: `calc((100% - 44px) * ${bar.value / max})` }} />
            <span className="bar-value">{bar.value}</span>
          </dd>
        </div>
      ))}
    </dl>
  );
}

function StepLine({ step }: { step: Step }) {
  // something breaking on purpose: a tick would be confusing
  const breaking = step.phase === 'PANNE' && step.status === 'PASS';
  return (
    <li className={`step ${breaking ? 'breaking' : step.status.toLowerCase()}`}>
      <span className="mark" role="img" aria-label={breaking ? 'panne' : WORDS[step.status]}>
        {breaking ? '⚡\uFE0E' : MARKS[step.status]}
      </span>
      <div>
        <p className="label">{step.label}</p>
        {step.detail && <p className="detail">{step.detail}</p>}
        {step.bars.length > 0 && <Bars bars={step.bars} />}
        {step.lines.length > 0 && (
          <ul className="lines">
            {step.lines.map((line, index) => (
              <li key={index} className={line.ok ? 'ok' : 'ko'}>
                <span role="img" aria-label={line.ok ? 'réussi' : 'échec'}>
                  {line.ok ? '✓' : '✗'}
                </span>
                {line.text}
              </li>
            ))}
          </ul>
        )}
        {step.trace && <Waterfall trace={step.trace} />}
        {step.observed !== null && (
          <p className="compare">
            {step.expected !== null && <span>Attendu : {step.expected}</span>}
            <span>
              {step.expected !== null ? 'Observé' : 'Résultat'} : <strong>{step.observed}</strong>
            </span>
          </p>
        )}
        {step.tech && (
          <details className="tech">
            <summary>Détail technique</summary>
            <code>{step.tech}</code>
          </details>
        )}
      </div>
      <span className="time">{step.status === 'RUNNING' ? '' : seconds(step.ms)}</span>
    </li>
  );
}

function StepList({ steps }: { steps: Step[] }) {
  return (
    <ol>
      {steps.map((step, index) => (
        <StepLine key={index} step={step} />
      ))}
    </ol>
  );
}

/** The steps, by phase of the story (Avant, Panne, Réaction, Retour); a plain list for an action without phases */
function Story({ steps }: { steps: Step[] }) {
  const phases = [...new Set(steps.map((step) => step.phase).filter((phase) => phase !== null))];
  return (
    <>
      {steps.some((step) => step.phase === null) && (
        <StepList steps={steps.filter((step) => step.phase === null)} />
      )}
      {phases.map((phase) => (
        <div key={phase} className={`phase ${phase.toLowerCase()}`}>
          <h3>{PHASES[phase]}</h3>
          <StepList steps={steps.filter((step) => step.phase === phase)} />
        </div>
      ))}
    </>
  );
}

/** One part of "run all": open while it runs or if it failed, else one line with its results */
function PartView({ title, steps, status }: { title: string; steps: Step[]; status: Status }) {
  const results = steps.flatMap((step) => step.observed ?? []).join(' · ');
  return (
    <details className={`part ${status.toLowerCase()}`} open={status !== 'PASS'}>
      <summary>
        <span className="mark" role="img" aria-label={WORDS[status]}>
          {MARKS[status]}
        </span>
        <span>
          <span className="label">{title}</span>
          {status !== 'RUNNING' && <span className="detail results">{results}</span>}
        </span>
        <span className="time">{status === 'RUNNING' ? '' : seconds(totalMs(steps))}</span>
      </summary>
      <Story steps={steps} />
    </details>
  );
}

/** A run of an action: its steps, live. */
export function RunView({ run, onHide }: { run: Run; onHide: () => void }) {
  const parts = partsOf(run);
  return (
    <section className="run" aria-label={run.title}>
      <div className="run-head">
        <h2>{run.title}</h2>
        <span className={`badge ${run.status.toLowerCase()}`}>
          {WORDS[run.status]}
          {run.status !== 'RUNNING' && ` en ${seconds(run.ms)}`}
        </span>
        {run.status !== 'RUNNING' && (
          <button type="button" className="secondary" onClick={onHide}>
            Masquer
          </button>
        )}
      </div>
      {parts.length > 0 ? parts.map((part) => <PartView key={part.title} {...part} />) : <Story steps={run.steps} />}
    </section>
  );
}
