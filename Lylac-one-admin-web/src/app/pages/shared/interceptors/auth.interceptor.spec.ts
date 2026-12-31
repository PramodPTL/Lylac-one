import { HttpRequest } from '@angular/common/http';
import { of } from 'rxjs';

import { AuthInterceptor } from './auth.interceptor';

describe('AuthInterceptor', () => {
  it('sends the token once there is one', () => {
    let token: string = null;
    const interceptor = new AuthInterceptor({ getToken: () => token } as any);
    const sent = () => {
      let header: string;
      const handle = (request: HttpRequest<any>) => {
        header = request.headers.get('Authorization');
        return of(null);
      };
      interceptor.intercept(new HttpRequest('GET', '/v1/x'), { handle }).subscribe();
      return header;
    };
    expect(sent()).toBeNull();
    token = 'jwt';
    expect(sent()).toBe('Bearer jwt');
  });
});
