import { Component, OnInit } from '@angular/core';
import { ToastrService } from 'ngx-toastr';
import { TranslateService } from '@ngx-translate/core';

import { ErpService } from '../services/erp.service';
import { ErpColumn, ErpRowAction } from '../shared/erp-table.component';

/** Employees, their branch roles, and custom roles (plan V1.5, V9.1). */
@Component({
  selector: 'ngx-erp-employees',
  templateUrl: './erp-employees.component.html',
  styleUrls: ['../erp-page.scss'],
  standalone: false,
})
export class ErpEmployeesComponent implements OnInit {
  employees: any[] = [];
  roles: any[] = [];
  permissions: { code: string; module: string }[] = [];
  rows: any[] = [];
  loading = true;
  canManageRoles = false;

  assign = { userId: null, branchId: null, roleId: null };
  editing: any = null;

  columns: ErpColumn[] = [
    { key: 'userName', title: 'ERP.COL.USER' },
    { key: 'name', title: 'ERP.COL.NAME' },
    { key: 'storeCode', title: 'ERP.COL.STORE' },
    { key: 'branch', title: 'ERP.COL.BRANCH' },
    { key: 'role', title: 'ERP.COL.ROLE' },
    { key: 'status', title: 'ERP.COL.STATUS', type: 'badge' },
  ];
  rowActions: ErpRowAction[] = [
    { id: 'deactivate', label: 'ERP.DEACTIVATE', when: r => r.assignmentId && r.status === 'ACTIVE' },
    { id: 'activate', label: 'ERP.ACTIVATE_ROLE', when: r => r.assignmentId && r.status === 'INACTIVE' },
  ];
  roleColumns: ErpColumn[] = [
    { key: 'code', title: 'ERP.COL.CODE' },
    { key: 'name', title: 'ERP.COL.NAME' },
    { key: 'systemRole', title: 'ERP.COL.SEEDED', type: 'bool' },
    { key: 'count', title: 'ERP.COL.PERMISSIONS', type: 'number' },
  ];
  roleActions: ErpRowAction[] = [{ id: 'edit', label: 'ERP.EDIT' }];

  constructor(public erp: ErpService, private toastr: ToastrService, private translate: TranslateService) { }

  ngOnInit() {
    this.canManageRoles = this.erp.can('roles.manage');
    this.erp.get('/permissions').subscribe(p => {
      this.permissions = Object.keys(p).map(code => ({ code, module: p[code] }))
        .sort((a, b) => (a.module + a.code).localeCompare(b.module + b.code));
    });
    this.load();
  }

  load() {
    this.loading = true;
    this.erp.get('/roles').subscribe(roles => {
      this.roles = roles.map(r => ({ ...r, count: r.permissions.length }));
      this.erp.get('/employees').subscribe(list => {
        this.employees = list;
        this.rows = this.toRows(list);
        this.loading = false;
      });
    });
  }

  private toRows(list: any[]): any[] {
    const branches = this.erp.context$.value?.branches || [];
    const branchName = (id: number) => (branches.find(b => b.id === id) || { code: id }).code;
    const roleName = (id: number) => (this.roles.find(r => r.id === id) || { name: id }).name;
    const rows = [];
    for (const e of list) {
      if (e.owner) {
        rows.push({ ...e, branch: '*', role: this.translate.instant('ERP.OWNER'), status: 'ACTIVE' });
      }
      for (const a of e.assignments) {
        rows.push({ ...e, assignmentId: a.id, branch: branchName(a.branchId), role: roleName(a.roleId),
          status: a.active ? 'ACTIVE' : 'INACTIVE' });
      }
      if (!e.owner && e.assignments.length === 0) {
        rows.push({ ...e, branch: '-', role: '-', status: '-' });
      }
    }
    return rows;
  }

  onAction(event: { action: string; row: any }) {
    const active = event.action === 'activate';
    this.erp.put(`/employees/assignments/${event.row.assignmentId}/active/${active}`, {}).subscribe(() => this.load());
  }

  saveAssignment() {
    this.erp.post('/employees/assignments', this.assign).subscribe(() => {
      this.toastr.success(this.translate.instant('ERP.SAVED'));
      this.assign = { userId: null, branchId: null, roleId: null };
      this.load();
    });
  }

  onRoleAction(event: { action: string; row: any }) {
    this.editing = { id: event.row.id, code: event.row.code, name: event.row.name,
      permissions: new Set<string>(event.row.permissions) };
  }

  newRole() {
    this.editing = { id: null, code: '', name: '', permissions: new Set<string>() };
  }

  toggle(code: string) {
    this.editing.permissions.has(code) ? this.editing.permissions.delete(code) : this.editing.permissions.add(code);
  }

  saveRole() {
    const body = { code: this.editing.code, name: this.editing.name, permissions: Array.from(this.editing.permissions) };
    const call = this.editing.id ? this.erp.put(`/roles/${this.editing.id}`, body) : this.erp.post('/roles', body);
    call.subscribe(() => {
      this.editing = null;
      this.toastr.success(this.translate.instant('ERP.SAVED'));
      this.load();
    });
  }
}
