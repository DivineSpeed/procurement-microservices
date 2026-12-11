import { useEffect, useState } from 'react';
import { loadResilience, type ResilienceData } from './api';

/** Resilience4j's settings, as the Config Server serves them from Git. */
export function ResilienceConfig() {
  const [data, setData] = useState<ResilienceData>();
  const [failed, setFailed] = useState(false);

  useEffect(() => {
    loadResilience()
      .then(setData)
      .catch(() => setFailed(true));
  }, []);

  return (
    <section className="card below">
      <h2>Réglages</h2>
      <p className="note">
        Lus dans le Config Server{data?.commit && <> (Git, commit <code>{data.commit}</code>)</>}
      </p>
      {failed || data?.values.length === 0 ? (
        <p className="error">Le Config Server ne répond pas</p>
      ) : !data ? (
        <p className="note">Lecture…</p>
      ) : (
        <table>
          <tbody>
            {data.values.map((value, index) => {
              const first = data.values[index - 1]?.pattern !== value.pattern;
              return (
                <tr key={value.pattern + value.label} title={value.file}>
                  <th scope="row">{first ? value.pattern : ''}</th>
                  <td>{value.label}</td>
                  <td>
                    <strong>{value.value}</strong>
                  </td>
                </tr>
              );
            })}
          </tbody>
        </table>
      )}
      {data && data.values.length > 0 && (
        <p className="note files">{[...new Set(data.values.map((value) => value.file))].join(', ')}</p>
      )}
    </section>
  );
}
