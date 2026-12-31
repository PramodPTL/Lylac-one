import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';

import { AppRoutingModule } from './app-routing.module';
import { AuthGuard } from './pages/shared/guards/auth.guard';
import { TokenService } from './pages/auth/services/token.service';

describe('root routes', () => {
  it('open the picture gallery only after signing in', () => {
    let token: string = null;
    TestBed.configureTestingModule({
      imports: [AppRoutingModule], providers: [{ provide: TokenService, useValue: { getToken: () => token } }],
    });
    const router = TestBed.inject(Router);
    const navigate = spyOn(router, 'navigate');
    expect(router.config.find(route => route.path === 'gallery').canActivate).toEqual([AuthGuard]);

    const guard = TestBed.inject(AuthGuard);
    expect(guard.canActivate(null, null)).toBeFalse();
    expect(navigate).toHaveBeenCalledOnceWith(['auth']);
    token = 'jwt';
    expect(guard.canActivate(null, null)).toBeTrue();
  });
});
