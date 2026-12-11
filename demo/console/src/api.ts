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

export type Phase = 'AVANT' | 'DEMO' | 'PANNE' | 'REACTION' | 'RETOUR';

export type Status = 'RUNNING' | 'PASS' | 'FAIL';

export interface Step {
  /** the part of the run it belongs to, when a run has several parts */
  group: string | null;
  /** the part of the story; null for an action without phases */
  phase: Phase | null;
  label: string;
  status: Status;
  detail: string | null;
  /** what happened inside, one line each */
  lines: { text: string; ok: boolean }[];
  /** a quantity per thing, drawn as bars */
  bars: { label: string; value: number }[];
  trace: Trace | null;
  /** the raw technical text */
  tech: string | null;
  expected: string | null;
  observed: string | null;
  ms: number;
}

/** A request's trace: its spans, parents before their children */
export interface Trace {
  id: string;
  spans: { service: string; label: string; depth: number; startMs: number; ms: number; error: string | null }[];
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

export interface Result {
  status: Status;
  ms: number;
}

export interface Live {
  connected: boolean;
  state: LiveState | null;
  run: Run | null;
  /** the last finished result of each action (and of each part of a run), by title */
  results: Record<string, Result>;
}

export function overall(steps: Step[]): Status {
  if (steps.some((step) => step.status === 'RUNNING')) {
    return 'RUNNING';
  }
  return steps.some((step) => step.status === 'FAIL') ? 'FAIL' : 'PASS';
}

export function totalMs(steps: Step[]): number {
  return steps.reduce((sum, step) => sum + step.ms, 0);
}

/** The parts of a run, in order; empty for a run without parts */
export function partsOf(run: Run): { title: string; steps: Step[]; status: Status }[] {
  const titles = [...new Set(run.steps.map((step) => step.group).filter((group) => group !== null))];
  return titles.map((title, index) => {
    const steps = run.steps.filter((step) => step.group === title);
    // the last part is over only when the run is (between two steps, none is running)
    const current = index === titles.length - 1 && run.status === 'RUNNING';
    return { title, steps, status: current ? 'RUNNING' : overall(steps) };
  });
}

function resultsOf(run: Run): Record<string, Result> {
  const results: Record<string, Result> = { [run.title]: { status: run.status, ms: run.ms } };
  for (const part of partsOf(run)) {
    results[part.title] = { status: part.status, ms: totalMs(part.steps) };
  }
  return results;
}

/** The live stream. Reconnects by itself, and gets the current state and run again when it does. */
export function useLive(): Live {
  const [live, setLive] = useState<Live>({ connected: false, state: null, run: null, results: {} });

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
        setLive((previous) => ({ ...previous, connected: true, run, results: { ...previous.results, ...resultsOf(run) } }));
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

export interface ResilienceData {
  /** the Git commit; null with the Config Server's local backend */
  commit: string | null;
  values: { pattern: string; label: string; value: string; file: string }[];
}

export async function loadResilience(): Promise<ResilienceData> {
  const response = await fetch('/api/resilience');
  if (!response.ok) {
    throw new Error(`HTTP ${response.status}`);
  }
  return (await response.json()) as ResilienceData;
}

export interface ConfigData {
  /** in the Config Server; null when it does not answer */
  value: string | null;
  commit: string | null;
  instances: { name: string; value: string | null }[];
}

export async function loadConfig(): Promise<ConfigData> {
  const response = await fetch('/api/config');
  if (!response.ok) {
    throw new Error(`HTTP ${response.status}`);
  }
  return (await response.json()) as ConfigData;
}

export interface MonitoringData {
  /** null when Prometheus does not answer */
  targets: { name: string; port: string | null; up: boolean }[] | null;
}

export async function loadMonitoring(): Promise<MonitoringData> {
  const response = await fetch('/api/monitoring');
  if (!response.ok) {
    throw new Error(`HTTP ${response.status}`);
  }
  return (await response.json()) as MonitoringData;
}
