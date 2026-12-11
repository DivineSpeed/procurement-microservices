import type { Trace } from './api';

/** Where the bars end, in % of the track: the rest is for the durations written after them */
const TRACK = 66;

/** A request's trace: one line per operation, placed and sized by its time. Red = failed (also in words). */
export function Waterfall({ trace }: { trace: Trace }) {
  const total = Math.max(1, ...trace.spans.map((span) => span.startMs + span.ms));
  return (
    <div className="waterfall">
      <ol>
        {trace.spans.map((span, index) => {
          const left = (span.startMs / total) * TRACK;
          const width = (span.ms / total) * TRACK;
          // a long text after a bar on the right would be cut off: it goes before the bar
          const before = span.error !== null && left > 40;
          const time = `${span.ms} ms${span.error ? ` · ${span.error}` : ''}`;
          return (
            <li key={index} title={`${span.label} : de ${span.startMs} à ${span.startMs + span.ms} ms`}>
              <span className="span-label" style={{ paddingLeft: span.depth * 14 }}>
                {span.label}
              </span>
              <span className="track">
                <span className={`span-bar ${span.error ? 'ko' : ''}`} style={{ left: `${left}%`, width: `${width}%` }} />
                <span className={`span-time ${span.error ? 'ko' : ''}`} style={before ? { right: `calc(${100 - left}% + 6px)` } : { left: `calc(${left + width}% + 6px)` }}>
                  {time}
                </span>
              </span>
            </li>
          );
        })}
      </ol>
      <a href={`http://localhost:9411/zipkin/traces/${trace.id}`} target="_blank" rel="noreferrer">
        Ouvrir cette trace dans Zipkin
      </a>
    </div>
  );
}
