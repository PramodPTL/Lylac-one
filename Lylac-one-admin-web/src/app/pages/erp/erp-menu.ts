import { MenuItem } from '../menu-item';
import { ErpService } from './services/erp.service';

interface ErpMenuItem extends MenuItem {
  feature?: string;
  permission?: string;
  /** Shown before the ERP is activated too: the owner activates it there. */
  entry?: boolean;
}

const item = (path: string, key: string, icon: string, feature?: string, permission?: string): ErpMenuItem => ({
  title: key, key, icon, link: `/pages/erp/${path}`, pathMatch: 'prefix', feature, permission,
});

/** Side menu of the ERP, which has its own tab and replaces the store admin menu there. */
export const erpMenuItems = (): ErpMenuItem[] => [
  { ...item('dashboard', 'ERP.NAV.DASHBOARD', 'home'), entry: true },
  item('products', 'ERP.NAV.PRODUCTS', 'pricetags', 'inventory', 'inventory.view'),
  item('inventory', 'ERP.NAV.INVENTORY', 'cube', 'inventory', 'inventory.view'),
  item('sales', 'ERP.NAV.SALES', 'shopping-cart', 'sales', 'sales.view'),
  item('purchasing', 'ERP.NAV.PURCHASING', 'car', 'purchasing', 'purchasing.view'),
  item('money', 'ERP.NAV.MONEY', 'credit-card', 'payments', 'payments.view'),
  item('accounting', 'ERP.NAV.ACCOUNTING', 'book-open', 'accounting', 'accounting.view'),
  item('gst', 'ERP.NAV.GST', 'percent', 'gst', 'gst.view'),
  item('reports', 'ERP.NAV.REPORTS', 'bar-chart-2', 'reports', 'reports.view'),
  item('documents', 'ERP.NAV.DOCUMENTS', 'file-text', 'documents', 'documents.view'),
  item('imports', 'ERP.NAV.IMPORTS', 'upload', 'import', 'import.manage'),
  item('employees', 'ERP.NAV.EMPLOYEES', 'people', 'employees', 'employees.manage'),
  item('counts', 'ERP.NAV.COUNTS', 'checkmark-square-2', 'inventory', 'inventory.count'),
  item('audit', 'ERP.NAV.AUDIT', 'shield', undefined, 'audit.view'),
  item('settings', 'ERP.NAV.SETTINGS', 'settings-2'),
];

/** Whether the business has activated the section, the plan has it and the user may see it. */
export const opensErpItem = (i: ErpMenuItem, erp: ErpService): boolean => erp.context$.value?.activated
  ? (!i.feature || erp.hasFeature(i.feature)) && (!i.permission || erp.can(i.permission))
  : !!i.entry;

/** Hides what the business has not activated, the plan lacks or the user may not see. */
export const applyErpAccess = (items: ErpMenuItem[], erp: ErpService) => {
  items.forEach(i => i.hidden = !opensErpItem(i, erp));
};
