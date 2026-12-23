/**
 * @license
 * Copyright Akveo. All Rights Reserved.
 * Licensed under the MIT License. See License.txt in the project root for license information.
 */

// This file is required by karma.conf.js and loads recursively all the .spec and framework files

// zone.js 0.13 no longer ships the dist/ files; zone.js/testing bundles the same test patches
// (long stack traces, proxy, sync-test, jasmine patch, async-test, fake-async-test).
import 'zone.js/testing';
import { NgModule } from '@angular/core';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { getTestBed } from '@angular/core/testing';
import {
  BrowserDynamicTestingModule,
  platformBrowserDynamicTesting,
} from '@angular/platform-browser-dynamic/testing';

// Since Angular 21, HttpClient is provided in the root injector by default. Without this
// module, specs whose components load data would send real requests to environment.apiUrl.
// The testing backend keeps every spec offline (requests stay pending unless a spec flushes them).
@NgModule({
  providers: [provideHttpClient(), provideHttpClientTesting()],
})
class OfflineHttpTestingModule {}

// Initialize the Angular testing environment. Since Angular 15 the Karma builder
// finds and loads the spec files itself and Karma starts once they are loaded.
getTestBed().initTestEnvironment(
  [BrowserDynamicTestingModule, OfflineHttpTestingModule],
  platformBrowserDynamicTesting(), {
    teardown: { destroyAfterEach: false },
},
);
