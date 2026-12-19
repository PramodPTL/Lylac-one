import { NO_ERRORS_SCHEMA } from '@angular/core';
import { AdminTestingModule } from '../../../../testing/admin-testing.module';
import { ComponentFixture, TestBed, waitForAsync } from '@angular/core/testing';

import { CataloguesListComponent } from './catalogues-list.component';

describe('CataloguesListComponent', () => {
  let component: CataloguesListComponent;
  let fixture: ComponentFixture<CataloguesListComponent>;

  beforeEach(waitForAsync(() => {
    TestBed.configureTestingModule({
      imports: [AdminTestingModule],
      declarations: [ CataloguesListComponent ],
      schemas: [NO_ERRORS_SCHEMA],
    })
    .compileComponents();
  }));

  beforeEach(() => {
    fixture = TestBed.createComponent(CataloguesListComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
