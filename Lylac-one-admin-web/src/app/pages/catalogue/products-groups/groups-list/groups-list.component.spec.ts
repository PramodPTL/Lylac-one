import { ComponentFixture, TestBed, waitForAsync } from '@angular/core/testing';

import { GroupsListComponent } from './groups-list.component';
import { adminTestingModule, signInTestAdmin, signOutTestAdmin } from '../../../../../testing/admin-testing';

describe('GroupsListComponent', () => {
  let component: GroupsListComponent;
  let fixture: ComponentFixture<GroupsListComponent>;

  beforeEach(() => signInTestAdmin());
  afterEach(() => signOutTestAdmin());

  beforeEach(waitForAsync(() => {
    TestBed.configureTestingModule(adminTestingModule(GroupsListComponent))
    .compileComponents();
  }));

  beforeEach(() => {
    fixture = TestBed.createComponent(GroupsListComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
