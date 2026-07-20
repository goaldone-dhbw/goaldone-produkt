import { beforeEach, describe, expect, it } from 'vitest';

import { AccountLinkingStorageService } from './account-linking-storage.service';

describe('AccountLinkingStorageService', () => {
  let service: AccountLinkingStorageService;

  beforeEach(() => {
    localStorage.clear();
    sessionStorage.clear();
    service = new AccountLinkingStorageService();
  });

  it('stores the account linking state in sessionStorage instead of localStorage', () => {
    const expiresAt = new Date(Date.now() + 5 * 60 * 1000).toISOString();

    service.savePendingLink('link-token', 'initiator@example.com', 'account-a-token', expiresAt);

    expect(service.getLinkToken()).toBe('link-token');
    expect(service.getInitiatorEmail()).toBe('initiator@example.com');
    expect(service.getAccountAToken()).toBe('account-a-token');

    expect(sessionStorage.getItem('pending_account_link_state')).not.toBeNull();

    expect(localStorage.getItem('account_a_token')).toBeNull();
    expect(localStorage.getItem('pending_link_token')).toBeNull();
    expect(localStorage.getItem('pending_link_initiator_email')).toBeNull();
  });

  it('clears expired account linking state automatically', () => {
    const expiredAt = new Date(Date.now() - 60 * 1000).toISOString();

    service.savePendingLink(
      'expired-link-token',
      'initiator@example.com',
      'account-a-token',
      expiredAt,
    );

    expect(service.getAccountAToken()).toBeNull();
    expect(sessionStorage.getItem('pending_account_link_state')).toBeNull();
  });

  it('removes legacy localStorage values when clearing the pending link', () => {
    localStorage.setItem('pending_link_token', 'legacy-link-token');
    localStorage.setItem('pending_link_initiator_email', 'legacy@example.com');
    localStorage.setItem('account_a_token', 'legacy-account-a-token');

    service.clearPendingLink();

    expect(localStorage.getItem('pending_link_token')).toBeNull();
    expect(localStorage.getItem('pending_link_initiator_email')).toBeNull();
    expect(localStorage.getItem('account_a_token')).toBeNull();
  });
});
