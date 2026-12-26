import { NgModule } from '@angular/core';


import { SharedModule } from '../../shared/shared.module';
import { ProductsComponent } from './products.component';
import { ProductsListComponent } from './products-list/products-list.component';
import { InlineNumberComponent } from './inline-number/inline-number.component';
import { ProductEditorComponent } from './product-editor/product-editor.component';
import { ProductCreationComponent } from './product-creation/product-creation.component';
import { ProductDetailsComponent } from './product-details/product-details.component';
import { ProductFormComponent } from './product-form/product-form.component';
import { QuillModule } from 'ngx-quill';
import { ManageInventoryComponent } from './inventory/manage-inventory/manage-inventory.component';
import { InventoryFormComponent } from './inventory/inventory-form/inventory-form.component';
import { InventoryCreationComponent } from './inventory/inventory-creation/inventory-creation.component';
import { InventoryDetailsComponent } from './inventory/inventory-details/inventory-details.component';
import { PricesListComponent } from './price/prices-list/prices-list.component';
import { PriceFormComponent } from './price/price-form/price-form.component';
import { ProductToCategoryComponent } from './product-to-category/product-to-category.component';
import { ProductAttributesComponent } from './attribute/product-attributes/product-attributes.component';
import { AttributeFormComponent } from './attribute/attribute-form/attribute-form.component';
import { AttributeRoutingModule } from './routing/attribute-routing.module';
import { ProductsRoutingModule } from './routing/products-routing.module';
import { PriceRoutingModule } from './routing/price-routing.module';
import { InventoryRoutingModule } from './routing/inventory-routing.module';
import { CustomModule } from '../../custom-component/custom.module';
import { ProductsImagesComponent } from './products-images/products-images.component';
import { ProductProperties } from './property/list/product-property.component';
import { ProductPropertyForm } from './property/form/product-property-form.component';
import { NbDialogModule } from '@nebular/theme';
import { ProductDiscountComponent } from './product-discount/product-discount.component';
import { ProductOrderingComponent } from './product-ordering/product-ordering.component';
import { ProductPharmacyComponent } from './product-pharmacy/product-pharmacy.component';
import { ProductRelationsComponent } from './product-relations/product-relations.component';


import { DragDropModule } from '@angular/cdk/drag-drop';

@NgModule({
    declarations: [
        ProductsComponent,
        ProductsListComponent,
        ProductEditorComponent,
        InlineNumberComponent,
        ProductCreationComponent,
        ProductFormComponent,
        ProductDetailsComponent,
        ProductToCategoryComponent,
        ManageInventoryComponent,
        InventoryDetailsComponent,
        InventoryCreationComponent,
        InventoryFormComponent,
        PricesListComponent,
        PriceFormComponent,
        ProductAttributesComponent,
        AttributeFormComponent,
        ProductsImagesComponent,
        ProductProperties,
        ProductPropertyForm,
        ProductDiscountComponent,
        ProductOrderingComponent,
        ProductPharmacyComponent,
        ProductRelationsComponent,
    ],
    imports: [
        ProductsRoutingModule,
        InventoryRoutingModule,
        PriceRoutingModule,
        AttributeRoutingModule,
        SharedModule,
        CustomModule,
        QuillModule,
        NbDialogModule.forChild(),
        DragDropModule,
    ],
})

export class ProductsModule {
}
