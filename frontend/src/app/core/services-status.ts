import { HttpClient } from '@angular/common/http';
import { DestroyRef, Injectable, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { catchError, map, of, switchMap, timer } from 'rxjs';
import { API } from './achat-api';
import { GatewayStatus, ServiceStatus } from './models';

/**
 * #71: one status chip per microservice. Polls the Gateway's GET /SpringMVC/status every 15 s: for each service, the
 * instances registered UP in Eureka (2 for produit-service when its 2nd instance runs). null = not known (the call
 * failed: the Gateway chip says why).
 */
@Injectable({ providedIn: 'root' })
export class ServicesStatus {
  private readonly http = inject(HttpClient);
  private readonly destroyRef = inject(DestroyRef);

  readonly services = signal<ServiceStatus[] | null>(null);

  start(): void {
    timer(0, 15000)
      .pipe(
        switchMap(() =>
          this.http.get<GatewayStatus>(`${API}/status`).pipe(
            map((status) => status.services),
            catchError(() => of(null)),
          ),
        ),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe((services) => this.services.set(services));
  }
}

/** "produit-service" -> "produit" (chip label) */
export function shortName(service: string): string {
  return service.replace(/-service$/, '');
}
