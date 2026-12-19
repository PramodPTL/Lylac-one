import { HttpTestingController } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { environment } from '../../../../environments/environment';
import { signInTestAdmin, signOutTestAdmin } from '../../../../testing/admin-testing';
import { BrandService } from '../../catalogue/brands/services/brand.service';
import { CategoryService } from '../../catalogue/categories/services/category.service';
import { FilesComponent } from '../../content/files/files.component';
import { VariationService } from '../../catalogue/options/services/variation.service';
import { ProductGroupsService } from '../../catalogue/products-groups/services/product-groups.service';
import { InventoryService } from '../../catalogue/products/services/inventory.service';
import { ProductImageService } from '../../catalogue/products/services/product-image.service';
import { TypesService } from '../../catalogue/types/services/types.service';
import { CustomersService } from '../../customers/services/customer.service';
import { OrderDetailsComponent } from '../../orders/order-details/order-details.component';
import { StoreService } from '../../store-management/services/store.service';
import { CrudService } from './crud.service';
import { UserService } from './user.service';

/** Each URL and verb here is a mapping of a controller in Lylac-one-api/sm-shop. */
describe('Admin API contract', () => {
  let backend: HttpTestingController;

  beforeEach(() => {
    signInTestAdmin();
    TestBed.configureTestingModule({});
    backend = TestBed.inject(HttpTestingController);
  });

  afterEach(() => signOutTestAdmin());

  const expectCall = (method: string, path: string) => {
    const request = backend.expectOne((r) => r.url === environment.apiUrl + path).request;
    expect(request.method).toBe(method);
    return request;
  };

  it('product groups', () => {
    const groups = TestBed.inject(ProductGroupsService);

    groups.createProductGroup({ code: 'G' }).subscribe();
    expectCall('POST', '/v1/private/products/group');
    groups.updateGroupActiveValue({ code: 'G' }).subscribe();
    expectCall('PATCH', '/v1/private/products/group/G');
    groups.addProductToGroup(5, 'G').subscribe();
    expectCall('POST', '/v1/private/products/5/group/G');
    groups.removeProductFromGroup(5, 'G').subscribe();
    expectCall('DELETE', '/v1/private/products/5/group/G');
    groups.getProductsByGroup('G', {}).subscribe();
    expectCall('GET', '/v1/products/group/G');
    groups.removeProductGroup('G').subscribe();
    expectCall('DELETE', '/v1/private/products/group/G');
  });

  it('file manager lists through the signed-in route', () => {
    const files = Object.create(FilesComponent.prototype) as FilesComponent;
    (files as any).crudService = TestBed.inject(CrudService);

    files.getFiles();
    expectCall('GET', '/v1/private/content/folder');
  });

  it('store details', () => {
    TestBed.inject(StoreService).getStore('S').subscribe();
    expectCall('GET', '/v1/merchant/store/S');
    TestBed.inject(UserService).getMerchant('S').subscribe();
    expectCall('GET', '/v1/merchant/store/S');
  });

  it('order page offers only allowed statuses and shows how the order is delivered', () => {
    const page = Object.create(OrderDetailsComponent.prototype) as OrderDetailsComponent;
    page.statusList = [{ id: 'ORDERED' }, { id: 'PROCESSED' }, { id: 'DELIVERED' }];
    page.orderDetailsData = { nextStatuses: ['PROCESSED'], attributes: [{ key: 'deliveryMethod', value: 'PICKUP' }] };

    expect(page.statusOptions.map(status => status.id)).toEqual(['PROCESSED']);
    expect(page.deliveryMethod).toBe('PICKUP');
  });

  it('inventory', () => {
    const inventory = TestBed.inject(InventoryService);

    inventory.getListOfInventories(7, { page: 0 }).subscribe();
    expect(expectCall('GET', '/v1/private/product/inventory').params.get('productId')).toBe('7');
    inventory.getInventoryById(7, 3).subscribe();
    expectCall('GET', '/v1/private/product/7/inventory/3');
    inventory.createInventory({ productId: 7 }).subscribe();
    expectCall('POST', '/v1/private/product/7/inventory');
    inventory.deleteInventory(7, 3).subscribe();
    expectCall('DELETE', '/v1/private/product/7/inventory/3');
  });

  it('brands, categories, variations and images', () => {
    TestBed.inject(BrandService).getBrandById('2').subscribe();
    expectCall('GET', '/v1/manufacturer/2');
    TestBed.inject(BrandService).deleteBrand(2).subscribe();
    expectCall('DELETE', '/v1/private/manufacturer/2');
    TestBed.inject(CategoryService).getCategoryById('4').subscribe();
    expectCall('GET', '/v1/category/id/4');
    TestBed.inject(VariationService).getListOfVariations().subscribe();
    expectCall('GET', '/v2/private/product/variations');
    TestBed.inject(ProductImageService).createImage(7, new FormData()).subscribe();
    expectCall('POST', '/v1/private/product/7/image');
  });

  it('sends the store as a query parameter on writes that name it', () => {
    TestBed.inject(TypesService).deleteType(1).subscribe();
    expect(expectCall('DELETE', '/v1/private/product/type/1').params.get('store')).toBe('TEST_STORE');
    TestBed.inject(CustomersService).deleteCustomer('9', 'OTHER').subscribe();
    expect(expectCall('DELETE', '/v1/private/customer/9').params.get('store')).toBe('OTHER');
  });
});
