import { ComponentFixture, TestBed, fakeAsync, tick } from '@angular/core/testing';
import { Router } from '@angular/router';
import { describe, it, expect, beforeEach, vi } from 'vitest';

import { AuthService } from '../../core/auth/auth.service';
import { AccountLinkingStorageService } from '../../core/services/account-linking-storage.service';
import { CallbackPageComponent } from './callback-page.component';

describe('CallbackPageComponent', () => {
  let fixture: ComponentFixture<CallbackPageComponent>;
  let authServiceMock: any;
  let accountLinkingStorageMock: any;
  let routerMock: any;

  beforeEach(async () => {
    authServiceMock = {
      hasValidAccessToken: vi.fn(),
    };

    accountLinkingStorageMock = {
      hasPendingLink: vi.fn(),
    };

    routerMock = {
      navigateByUrl: vi.fn(),
    };

    await TestBed.configureTestingModule({
      imports: [CallbackPageComponent],
      providers: [
        { provide: AuthService, useValue: authServiceMock },
        { provide: AccountLinkingStorageService, useValue: accountLinkingStorageMock },
        { provide: Router, useValue: routerMock },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(CallbackPageComponent);
  });

  it('should not navigate to protected area when access token is invalid', fakeAsync(() => {

    authServiceMock.hasValidAccessToken.mockReturnValue(false);

    fixture.detectChanges();
    tick(900);

    expect(routerMock.navigateByUrl).not.toHaveBeenCalled();
  }));
});
