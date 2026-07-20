import { Injectable } from '@angular/core';

interface PendingAccountLinkState {
  linkToken: string;
  initiatorEmail: string;
  accountAToken: string;
  createdAt: number;
  expiresAt?: string;
}

@Injectable({
  providedIn: 'root',
})
export class AccountLinkingStorageService {
  private readonly pendingLinkStateKey = 'pending_account_link_state';

  private readonly legacyLinkTokenKey = 'pending_link_token';
  private readonly legacyInitiatorEmailKey = 'pending_link_initiator_email';
  private readonly legacyAccountATokenKey = 'account_a_token';

  private readonly fallbackMaxAgeMs = 10 * 60 * 1000;

  savePendingLink(
    linkToken: string,
    initiatorEmail: string,
    accountAToken: string,
    expiresAt?: string,
  ): void {
    this.clearPendingLink();

    const state: PendingAccountLinkState = {
      linkToken,
      initiatorEmail,
      accountAToken,
      createdAt: Date.now(),
      expiresAt,
    };

    sessionStorage.setItem(this.pendingLinkStateKey, JSON.stringify(state));
  }

  getLinkToken(): string | null {
    return this.getPendingLinkState()?.linkToken ?? null;
  }

  getInitiatorEmail(): string | null {
    return this.getPendingLinkState()?.initiatorEmail ?? null;
  }

  getAccountAToken(): string | null {
    return this.getPendingLinkState()?.accountAToken ?? null;
  }

  hasPendingLink(): boolean {
    return this.getPendingLinkState() !== null;
  }

  clearPendingLink(): void {
    sessionStorage.removeItem(this.pendingLinkStateKey);

    localStorage.removeItem(this.legacyLinkTokenKey);
    localStorage.removeItem(this.legacyInitiatorEmailKey);
    localStorage.removeItem(this.legacyAccountATokenKey);
  }

  private getPendingLinkState(): PendingAccountLinkState | null {
    const rawState = sessionStorage.getItem(this.pendingLinkStateKey);

    if (!rawState) {
      this.clearLegacyLocalStorageValues();
      return null;
    }

    try {
      const state = JSON.parse(rawState) as PendingAccountLinkState;

      if (!state.linkToken || !state.initiatorEmail || !state.accountAToken) {
        this.clearPendingLink();
        return null;
      }

      if (this.isExpired(state)) {
        this.clearPendingLink();
        return null;
      }

      this.clearLegacyLocalStorageValues();
      return state;
    } catch {
      this.clearPendingLink();
      return null;
    }
  }

  private isExpired(state: PendingAccountLinkState): boolean {
    if (state.expiresAt) {
      return Date.parse(state.expiresAt) <= Date.now();
    }

    return Date.now() - state.createdAt > this.fallbackMaxAgeMs;
  }

  private clearLegacyLocalStorageValues(): void {
    localStorage.removeItem(this.legacyLinkTokenKey);
    localStorage.removeItem(this.legacyInitiatorEmailKey);
    localStorage.removeItem(this.legacyAccountATokenKey);
  }
}
