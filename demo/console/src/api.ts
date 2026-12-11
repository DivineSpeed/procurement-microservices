/** The JSON of demo-control (live/LiveState.java, run/Run.java), and the two ways to talk to it. */
import { useEffect, useState } from 'react';

export interface Container {
  name: string;
  state: string;
  /** healthy, unhealthy, starting, or '' without a health check */
  health: string;
}

export interface EurekaInstance {
  id: string;
  address: string;
  port: number;
  status: string;
}

export interface EurekaService {
  name: string;
  instances: EurekaInstance[];
}

/** null = could not be read: shown as unknown, never as zero */
export interface LiveState {
  containers: Container[];
  services: EurekaService[] | null;
  circuit: string | null;
  pendingInvoices: number | null;
  chaos: string | null;
}

export type Status = 'RUNNING' | 'PASS' | 'FAIL';

export interface Step {
  label: string;
  status: Status;
  detail: string | null;
  expected: string | null;
  observed: string | null;
  ms: number;
}

export interface Run {
  id: number;
  action: string;
  title: string;
  status: Status;
  startedAt: string;
  ms: number;
  steps: Step[];
}

export interface Live {
  connected: boolean;
  state: LiveState | null;
  run: Run | null;
}

/** The live stream. Reconnects by itself, and gets the current state and run again when it does. */
export function useLive(): Live {
  const [live, setLive] = useState<Live>({ connected: false, state: null, run: null });

  useEffect(() => {
    let source: EventSource;
    let retry: number | undefined;

    const connect = () => {
      source = new EventSource('/api/stream');
      source.addEventListener('state', (event) => {
        const state = JSON.parse(event.data) as LiveState;
        setLive((previous) => ({ ...previous, connected: true, state }));
      });
      source.addEventListener('run', (event) => {
        const run = JSON.parse(event.data) as Run;
        setLive((previous) => ({ ...previous, connected: true, run }));
      });
      source.onerror = () => {
        setLive((previous) => ({ ...previous, connected: false }));
        // the browser retries a lost connection, but gives up on an error answer (nginx's 502): we retry that one
        if (source.readyState === EventSource.CLOSED) {
          retry = setTimeout(connect, 3000);
        }
      };
    };

    connect();
    return () => {
      clearTimeout(retry);
      source.close();
    };
  }, []);

  return live;
}

/** Starts an action; its steps arrive on the stream. Returns an error message, or null when it started. */
export async function startAction(action: string): Promise<string | null> {
  try {
    const response = await fetch(`/api/runs/${action}`, { method: 'POST', headers: { 'X-Demo-Console': '1' } });
    if (response.ok) {
      return null;
    }
    const body = (await response.json().catch(() => null)) as { erreur?: string } | null;
    return body?.erreur ?? `Erreur HTTP ${response.status}`;
  } catch {
    return 'Le module de démonstration ne répond pas';
  }
}

/** One part of the overview: data, or the reason it could not be read */
export interface Part<T> {
  data: T | null;
  error: string | null;
}

export interface Route {
  id: string;
  uri: string;
  paths: string[];
}

export interface Database {
  name: string;
  user: string;
  rows: Record<string, number>;
  refused: string[];
  notRefused: string[];
  isolated: boolean;
}

export interface OverviewData {
  routes: Part<Route[]>;
  databases: Part<Database[]>;
}

export async function loadOverview(): Promise<OverviewData> {
  const response = await fetch('/api/overview');
  if (!response.ok) {
    throw new Error(`Le module de démonstration répond HTTP ${response.status}`);
  }
  return (await response.json()) as OverviewData;
}
