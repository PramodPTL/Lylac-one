import { of } from 'rxjs';
import { RegisterComponent } from './register.component';

describe('RegisterComponent signup request', () => {
  let component: RegisterComponent;
  let auth: any;
  let toastr: any;
  let translate: any;

  beforeEach(() => {
    auth = jasmine.createSpyObj('AuthService', ['checkIfStoreExist', 'checkIfEmailExist', 'register']);
    auth.checkIfStoreExist.and.returnValue(of({ exists: false }));
    auth.checkIfEmailExist.and.returnValue(of({ exists: false }));
    auth.register.and.returnValue(of({}));
    toastr = jasmine.createSpyObj('ToastrService', ['success']);
    translate = jasmine.createSpyObj('TranslateService', ['instant']);
    const config: any = { getListOfCountries: () => of([]) };
    const router: any = jasmine.createSpyObj('Router', ['navigate']);
    component = new RegisterComponent({} as any, auth, router, toastr, translate, config);
    Object.assign(component.user, {
      email: ' Owner@Example.com ',
      code: ' sharma_medico ',
      phone: '9876543210',
      state: 'Maharashtra',
    });
  });

  it('checks and submits the upper-cased store code', () => {
    component.onRegister();

    expect(auth.checkIfStoreExist).toHaveBeenCalledWith('SHARMA_MEDICO');
    expect(auth.register.calls.mostRecent().args[0].code).toBe('SHARMA_MEDICO');
  });

  it('sends the phone and the lower-cased email, and no url', () => {
    component.onRegister();

    const request = auth.register.calls.mostRecent().args[0];
    expect(request.phone).toBe('9876543210');
    expect(request.email).toBe('owner@example.com');
    expect(request.stateProvince).toBe('Maharashtra');
    expect('url' in request).toBeFalse();
    expect(translate.instant).toHaveBeenCalledWith('REGISTER_FORM.SUCCESS', { email: 'owner@example.com' });
  });
});
