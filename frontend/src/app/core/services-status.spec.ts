import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ServicesStatus, shortName } from './services-status';

/** #71: the per-service chips' data, from the Gateway's GET /SpringMVC/status */
describe('ServicesStatus', () => {
  let http: HttpTestingController;
  let status: ServicesStatus;
  const nextTick = () => new Promise((resolve) => setTimeout(resolve, 0));

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    status = TestBed.inject(ServicesStatus);
  });

  it('keeps the services and their instances', async () => {
    expect(status.services()).toBeNull();
    status.start();
    await nextTick();
    http.expectOne('/SpringMVC/status').flush({
      checkedAt: '2026-12-10T10:00:00Z',
      services: [{ name: 'produit-service', instances: 2, ports: [8091, 8191] }],
    });
    expect(status.services()).toEqual([{ name: 'produit-service', instances: 2, ports: [8091, 8191] }]);
  });

  it('is unknown (null) when the call fails', async () => {
    status.start();
    await nextTick();
    http.expectOne('/SpringMVC/status').flush(null, { status: 503, statusText: 'Service Unavailable' });
    expect(status.services()).toBeNull();
  });

  it('shortens the chip labels', () => {
    expect(shortName('fournisseur-service')).toBe('fournisseur');
  });
});
