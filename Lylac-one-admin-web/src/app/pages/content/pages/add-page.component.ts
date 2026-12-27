import { Component, OnInit } from '@angular/core';
import { UntypedFormArray, UntypedFormBuilder, UntypedFormGroup, Validators } from '@angular/forms';
import { CrudService } from '../../shared/services/crud.service';
import { ActivatedRoute, Router } from '@angular/router';
import { ToastrService } from 'ngx-toastr';
import { ConfigService } from '../../shared/services/config.service';
import { ImageBrowserComponent } from '../../../@theme/components/image-browser/image-browser.component';
import { NbDialogService } from '@nebular/theme';
import { validators } from '../../shared/validation/validators';
import { slugify } from '../../shared/utils/slugifying';

import { TranslateService } from '@ngx-translate/core';
import { buildQuillModules, quillHtmlValueGetter } from '../../shared/editor/quill-config';
import { asList } from '../../shared/utils/as-list';
import { textLanguage } from '../../shared/utils/languages';

@Component({
    selector: 'add-page',
    templateUrl: './add-page.component.html',
    styleUrls: ['./add-page.component.scss'],
    standalone: false,
})
export class AddPageComponent implements OnInit {

  loader = false;
  uniqueCode: string;//identifier fromroute
  form: UntypedFormGroup;
  content: any;

  loadingList = false;
  // visible: any = false;
  // descData: any;
  // updatedID: any;
  // mainmenu: any = false;
  // code: string = '';
  // order: number = 0;
  action = 'save';
  // language: string = 'en';
  // description: Array<any> = []
  languages = [];

  defaultLanguage = textLanguage();
  //changed from seo section
  currentLanguage = textLanguage();

  isCodeExists = false;
  message = '';
  public scrollbarOptions = { axis: 'y', theme: 'minimal-dark' };


  editorConfig = buildQuillModules((insert) => this.customButton(insert));
  htmlValueGetter = quillHtmlValueGetter;
  constructor(
    private crudService: CrudService,
    public router: Router,
    private toastr: ToastrService,
    private configService: ConfigService,
    private dialogService: NbDialogService,
    private activatedRoute: ActivatedRoute,
    private fb: UntypedFormBuilder,
    private translate: TranslateService,
  ) {

  }

  ngOnInit() {
    this.loader = true;
    this.uniqueCode = this.activatedRoute.snapshot.paramMap.get('code');
    this.createForm();

    const languages = this.configService.getListOfSupportedLanguages(localStorage.getItem('merchant'))
      .subscribe((languages) => {
        this.languages = [...asList(languages)];
        this.addFormArray();//create array
        if (this.uniqueCode != null) {
          this.action = 'edit';
          this.getPage();
        } else {
          this.loader = false;
        }

      }, error => {
        this.toastr.error(error.error.message);
        this.loader = false;
      });
  }

  private getPage() {
    this.crudService.get('/v1/content/pages/' + this.uniqueCode + '?lang=_all')
      .subscribe(data => {
        // this.updatedID = data.id;
        this.content = data;
        this.fillForm();
        this.loader = false;

      }, error => {
      });
  }



  private createForm() {
    this.form = this.fb.group({
      id: [''],
      code: ['', [Validators.required, Validators.pattern(validators.alphanumeric)]],
      visible: [false],
      mainmenu: [false],
      order: [0],
      selectedLanguage: [this.defaultLanguage, [Validators.required]],
      descriptions: this.fb.array([]),
    });
  }

  addFormArray() {
    const control = <UntypedFormArray>this.form.controls.descriptions;
    this.languages.forEach(lang => {
      control.push(
        this.fb.group({
          language: [lang.code, [Validators.required]],
          description: [''],
          title: [''],
          metaDescription: [''],
          name: ['', [Validators.required]],
          friendlyUrl: ['', [Validators.required]],
        }),
      );
    });
  }

  private fillForm() {
    this.form.patchValue({
      id: this.content.id,
      code: this.content.code,
      visible: this.content.visible,
      mainmenu: this.content.mainmenu,
      selectedLanguage: this.defaultLanguage,
      descriptions: [],
    });
    this.fillFormArray();
    this.findInvalidControls();

  }

  fillFormArray() {
    this.form.value.descriptions.forEach((desc, index) => {
      if (this.content != null && this.content.descriptions) {
        this.content.descriptions.forEach((description) => {
          if (desc.language === description.language) {
            (<UntypedFormArray>this.form.get('descriptions')).at(index).patchValue({
              language: description.language,
              name: description.name,
              friendlyUrl: description.friendlyUrl,
              description: description.description,
              title: description.title,
              metaDescription: description.metaDescription,
            });
          }
        });
      }
    });
  }

  public findInvalidControls() {
    const invalid = [];
    console.log(this.form.controls);
    const controls = this.form.controls;
    for (const name in controls) {
      // console.log(name)
      // console.log(controls[name])
      if (controls[name].invalid) {
        invalid.push(name);
      }
    }
    console.log(invalid);
    if (invalid.length > 0) {
      this.toastr.error(this.translate.instant('COMMON.FILL_REQUIRED_FIELDS'));
    }
    return invalid;
  }
  selectLanguage(lang) {
    this.form.patchValue({
      selectedLanguage: lang,
    });
    this.currentLanguage = lang;
    this.fillFormArray();
  }

  get code() {
    return this.form.get('code');
  }

  get descriptions(): UntypedFormArray {
    return <UntypedFormArray>this.form.get('descriptions');
  }

  get selectedLanguage() {
    return this.form.get('selectedLanguage');
  }

  focusOutFunction(event) {
    console.log(event);
    const code = event.target.value.trim();
    this.crudService.get('/v1/private/content/page/' + code + '/exists')
      .subscribe(res => {
        this.isCodeExists = res.exists;
      });
  }
  urlTitle(event, index) {
    (<UntypedFormArray>this.form.get('descriptions')).at(index).patchValue({
      friendlyUrl: slugify(event),
    });
  }

  createPages() {
    this.form.markAllAsTouched();
    if (this.findInvalidControls().length > 0) {
      return;
    }

    // this.loadingList = true;

    //manouver resulting object
    const object = this.form.value;

    //remove un necessary
    delete object.selectedLanguage;


    console.log(object);



    if (object.id) {
      this.crudService.put('/v1/private/content/page/' + object.id, object)
        .subscribe(data => {
          this.loadingList = false;
          this.toastr.success('Page updated successfully');
          this.router.navigate(['/pages/content/pages/list']);
        }, error => {
          this.loadingList = false;
        });
    } else {
      this.crudService.post('/v1/private/content/page', object)
        .subscribe(data => {
          console.log(data);
          this.loadingList = false;
          this.toastr.success('Page added successfully');
          this.router.navigate(['/pages/content/pages/list']);
        }, error => {
          this.loadingList = false;
        });
    }

  }




  goToback() {
    this.router.navigate(['/pages/content/pages/list']);
  }
  customButton(insert: (url: string) => void) {
    this.dialogService.open(ImageBrowserComponent, {}).onClose.subscribe((name) => name && insert(name));
  }
}
