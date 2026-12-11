import type { Run, Status, Step } from './api';

const WORDS: Record<Status, string> = { RUNNING: 'en cours', PASS: 'réussi', FAIL: 'échec' };
const MARKS: Record<Status, string> = { RUNNING: '', PASS: '✓', FAIL: '✗' };

function seconds(ms: number): string {
  return ms < 1000 ? `${ms} ms` : `${(ms / 1000).toLocaleString('fr-FR', { maximumFractionDigits: 1 })} s`;
}

function StepLine({ step }: { step: Step }) {
  return (
    <li className={`step ${step.status.toLowerCase()}`}>
      <span className="mark" role="img" aria-label={WORDS[step.status]}>
        {MARKS[step.status]}
      </span>
      <div>
        <p className="label">{step.label}</p>
        {step.detail && <p className="detail">{step.detail}</p>}
        {step.expected !== null && (
          <p className="compare">
            <span>Attendu : {step.expected}</span>
            <span>
              Observé : <strong>{step.observed}</strong>
            </span>
          </p>
        )}
      </div>
      <span className="time">{step.status === 'RUNNING' ? '' : seconds(step.ms)}</span>
    </li>
  );
}

/** A run of an action: its steps, live. */
export function RunView({ run, onHide }: { run: Run; onHide: () => void }) {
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
      <ol>
        {run.steps.map((step, index) => (
          <StepLine key={index} step={step} />
        ))}
      </ol>
    </section>
  );
}
