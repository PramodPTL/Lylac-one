import { Component, OnInit, ViewChild } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { UntypedFormBuilder, UntypedFormGroup, Validators } from '@angular/forms';

import { validators } from '../../../shared/validation/validators';
import { CatalogService } from '../services/catalog.service';
import { ShowcaseDialogComponent } from '../../../shared/components/showcase-dialog/showcase-dialog.component';
import { NbDialogService } from '@nebular/theme';
import { ToastrService } from 'ngx-toastr';
import { TranslateService } from '@ngx-translate/core';
import { Description } from '../../../shared/models/description';

interface CatalogueCategory {
  [key: string]: unknown;
}

interface Catalogue {
  code: string;
  visible: boolean;
  id: string | number;
  category: CatalogueCategory[];
}

interface CatalogCodeCheckResponse {
  exists: boolean;
}

interface CatalogueFormValue {
  code: string;
  visible: boolean;
}

@Component({
    selector: 'ngx-catalogue-form',
    templateUrl: './catalogue-form.component.html',
    styleUrls: ['./catalogue-form.component.scss'],
    standalone: false,
})
export class CatalogueFormComponent implements OnInit {
  @ViewChild('tree', { static: false }) tree: unknown;
  form: UntypedFormGroup | undefined;
  loader: boolean = false;
  isCodeUnique: boolean = true;
  nodes: CatalogueCategory[] = [];
  category: CatalogueCategory[] = [];
  catalog: Catalogue | undefined;
  options: {
    allowDrag: boolean;
    levelPadding: number;
    useVirtualScroll: boolean;
    animateExpand: boolean;
    scrollOnActivate: boolean;
    animateSpeed: number;
    animateAcceleration: number;
  } = {
    allowDrag: true,
    levelPadding: 10,
    useVirtualScroll: true,
    animateExpand: true,
    scrollOnActivate: true,
    animateSpeed: 30,
    animateAcceleration: 1.2,
    //displayField: 'description.name'
  };

  constructor(
    //https://github.com/khan4019/tree-grid-directive
    private activatedRoute: ActivatedRoute,
    private fb: UntypedFormBuilder,
    private catalogService: CatalogService,
    private dialogService: NbDialogService,
    private toastr: ToastrService,
    private translate: TranslateService,
    private router: Router,
  ) {}

  ngOnInit(): void {
    const catalogId: string | null =
      this.activatedRoute.snapshot.paramMap.get('catalogId');
    this.createForm();
    if (catalogId) {
      this.catalogService
        .getCatalogById(catalogId)
        .subscribe((res: Catalogue) => {
          this.catalog = res;
          this.nodes = res.category;
          //filter entry
          this.filterEntry();
          this.fillForm();
        });
    }
  }

  filterEntry(): void {
    let productsArray: CatalogueCategory[] = [];
    let categoryArray: CatalogueCategory[] = [];
    if (this.nodes.length > 0) {
      this.nodes.forEach(function(entry: CatalogueCategory): void {
        console.log(JSON.stringify(entry));
        //if(entry.category != null) {
        //  categoryArray.push(entry.category)
        //}
      });
    }

    //console.log('ProductsArray => ' + JSON.stringify(productsArray));
    this.category = categoryArray;
  }

  get code(): any {
    return this.form?.get('code')!;
  }

  private createForm(): void {
    this.form = this.fb.group({
      code: [
        '',
        [Validators.required, Validators.pattern(validators.alphanumeric)],
      ],
      visible: [false],
    });
  }

  private fillForm(): void {
    this.form?.patchValue({
      code: this.catalog?.code,
      visible: this.catalog?.visible,
    });
  }

  checkCode(event: Event): void {
    const code: string = (event.target as HTMLInputElement).value.trim();
    this.catalogService
      .checkCatalogCode(code)
      .subscribe((res: CatalogCodeCheckResponse) => {
        this.isCodeUnique = !(res.exists && this.catalog?.code !== code);
      });
  }

  save(): void {
    if (this.catalog) {
      this.catalogService
        .updateCatalog(this.catalog.id, this.form?.value as CatalogueFormValue)
        .subscribe((res: unknown): void => {
          this.toastr.success(
            this.translate.instant('CATALOG.CATALOG_UPDATED'),
          );
        });
    } else {
      this.catalogService
        .createCatalog(this.form?.value as CatalogueFormValue)
        .subscribe((res: unknown): void => {
          this.toastr.success(
            this.translate.instant('CATALOG.CATALOG_CREATED'),
          );
        });
    }
  }

  remove(): void {
    this.dialogService
      .open(ShowcaseDialogComponent, {})
      .onClose.subscribe((res: boolean): void => {
        if (res) {
          this.catalogService
            .deleteCatalog(this.catalog?.id)
            .subscribe((data: unknown): void => {
              this.toastr.success(
                this.translate.instant('CATALOG.CATALOG_REMOVED'),
              );
              this.router.navigate([
                'pages/catalogue/catalogues/catalogues-list',
              ]);
            });
        }
      });
  }
  goToback(): void {
    this.router.navigate(['pages/catalogue/catalogues/catalogues-list']);
  }
}
