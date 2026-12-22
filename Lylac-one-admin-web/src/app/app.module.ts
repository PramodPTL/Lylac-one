/**
 * @license
 * Copyright Akveo. All Rights Reserved.
 * Licensed under the MIT License. See License.txt in the project root for license information.
 */
import { APP_BASE_HREF } from '@angular/common';
import { OVERLAY_DEFAULT_CONFIG } from '@angular/cdk/overlay';
import { BrowserModule } from '@angular/platform-browser';
import { BrowserAnimationsModule } from '@angular/platform-browser/animations';
import { NgModule } from '@angular/core';
import { HTTP_INTERCEPTORS, HttpClient, provideHttpClient, withInterceptorsFromDi } from '@angular/common/http';
import { ErrorHandler } from '@angular/core';

import { CoreModule } from './@core/core.module';
import { AppComponent } from './app.component';
import { AppRoutingModule } from './app-routing.module';
import { ThemeModule } from './@theme/theme.module';
import { QuillModule } from 'ngx-quill';
import { QUILL_ROOT_CONFIG } from './pages/shared/editor/quill-config';
import { AuthInterceptor } from './pages/shared/interceptors/auth.interceptor';
import {
  TranslateLoader,
  TranslateModule,
  TranslateService,
} from '@ngx-translate/core';
import { TranslateHttpLoader } from '@ngx-translate/http-loader';
import { NbDateFnsDateModule } from '@nebular/date-fns';
import { NbMomentDateModule } from '@nebular/moment';
import { StoreInterceptor } from './pages/shared/interceptors/store.interceptor';
import { ErpBranchInterceptor } from './pages/shared/interceptors/erp-branch.interceptor';
import { GlobalHttpInterceptorService } from './pages/shared/interceptors/globalError.interceptor';
import { ToastrModule } from 'ngx-toastr';
import { ImageBrowserComponent } from './@theme/components/image-browser/image-browser.component';
import { ResetPasswordComponent } from './pages/auth/resetpassword/reset.component';
import { CustomComponent } from './pages/custom-component/custom.component';
import { EqualValidator } from './pages/shared/validation/equal-validator';
import { TinyMCEComponent } from './@theme/components/tiny-mce/tiny-mce.component';
import { ManageAddComponent } from './pages/customers/manageoptions/add.component';
import { OptionsAddComponent } from './pages/customers/options/add.component';
import { ValueAddComponent } from './pages/customers/optionsvalue/add.component';
@NgModule({ declarations: [
        AppComponent,
        ResetPasswordComponent,
        EqualValidator,
        ImageBrowserComponent,
        TinyMCEComponent,
        CustomComponent,
        ManageAddComponent,
        ValueAddComponent,
        OptionsAddComponent,
    ],
    bootstrap: [AppComponent], imports: [BrowserModule,
        BrowserAnimationsModule,
        AppRoutingModule,
        NbDateFnsDateModule.forRoot({
            format: 'yyyy-MM-dd',
        }),
        NbMomentDateModule,
        QuillModule.forRoot(QUILL_ROOT_CONFIG),
        ThemeModule.forRoot(),
        CoreModule.forRoot(),
        TranslateModule.forRoot({
            loader: {
                provide: TranslateLoader,
                useFactory: HttpLoaderFactory,
                deps: [HttpClient],
            },
        }),
        ToastrModule.forRoot()], providers: [
        { provide: APP_BASE_HREF, useValue: '/' },
        // Nebular 17 overlays (select, menu, dialog) predate the native popover that CDK 21 uses by default.
        { provide: OVERLAY_DEFAULT_CONFIG, useValue: { usePopover: false } },
        {
            provide: HTTP_INTERCEPTORS,
            useClass: AuthInterceptor,
            multi: true,
        },
        {
            provide: HTTP_INTERCEPTORS,
            useClass: StoreInterceptor,
            multi: true,
        },
        {
            provide: HTTP_INTERCEPTORS,
            useClass: ErpBranchInterceptor,
            multi: true,
        },
        {
            provide: HTTP_INTERCEPTORS,
            useClass: GlobalHttpInterceptorService,
            multi: true,
        },
        TranslateService,
        provideHttpClient(withInterceptorsFromDi()),
    ] })
export class AppModule { }

export function HttpLoaderFactory(http: HttpClient) {
  return new TranslateHttpLoader(http, './assets/i18n/', '.json');
}

