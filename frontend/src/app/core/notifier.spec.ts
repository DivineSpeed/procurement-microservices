import { HttpErrorResponse } from '@angular/common/http';
import { describeError } from './notifier';

/** #71: the reasons shown in the snackbar, including the problem body's "detail" of the services and the Gateway */
describe('describeError', () => {
  const error = (status: number, body: unknown = null) => new HttpErrorResponse({ status, error: body });

  it('explains the security answers of the Gateway', () => {
    expect(describeError(error(401))).toContain('session expirée');
    expect(describeError(error(403))).toContain('administrateur');
  });

  it('adds the reason sent by the service', () => {
    expect(describeError(error(400, { status: 400, detail: 'fournisseurId is required' }))).toBe(
      'requête invalide (400) : fournisseurId is required',
    );
    expect(describeError(error(404, { status: 404, detail: 'Produit 42 not found' }))).toBe('introuvable (404) : Produit 42 not found');
  });

  it('keeps the generic texts without a problem body', () => {
    expect(describeError(error(400))).toBe('requête invalide (400)');
    expect(describeError(error(0))).toBe('API injoignable');
    expect(describeError(error(429))).toContain('429');
    expect(describeError('boom')).toBe('erreur inattendue');
  });
});
