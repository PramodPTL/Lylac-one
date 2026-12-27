import { NO_ERRORS_SCHEMA, Type } from '@angular/core';
import { TestModuleMetadata } from '@angular/core/testing';
import { FormsModule, ReactiveFormsModule } from '@angular/forms';
import { provideRouter } from '@angular/router';
import { NbDialogService, NbThemeModule } from '@nebular/theme';
import { TranslateModule } from '@ngx-translate/core';
import { ToastrModule } from 'ngx-toastr';

/**
 * Test module for a component "should create" spec. HTTP is already offline (see test.ts).
 * Child elements of other modules are left unknown (NO_ERRORS_SCHEMA); pipes and forms are real.
 */
export const adminTestingModule = (component: Type<unknown>, extra: TestModuleMetadata = {}): TestModuleMetadata => ({
  declarations: [component, ...(extra.declarations ?? [])],
  imports: [
    FormsModule,
    ReactiveFormsModule,
    TranslateModule.forRoot(),
    ToastrModule.forRoot(),
    NbThemeModule.forRoot(),
    ...(extra.imports ?? []),
  ],
  providers: [
    provideRouter([]),
    { provide: NbDialogService, useValue: jasmine.createSpyObj('NbDialogService', ['open']) },
    ...(extra.providers ?? []),
  ],
  schemas: [NO_ERRORS_SCHEMA],
});

/** Signs in a fake superadmin for components that read the roles and store from localStorage. */
export const signInTestAdmin = (roles: Record<string, boolean> = { isSuperadmin: true }) => {
  localStorage.setItem('roles', JSON.stringify(roles));
  localStorage.setItem('merchant', 'TEST_STORE');
  localStorage.setItem('userId', '1');
};

export const signOutTestAdmin = () => {
  ['roles', 'merchant', 'userId', 'token'].forEach((key) => localStorage.removeItem(key));
  sessionStorage.clear();
};
