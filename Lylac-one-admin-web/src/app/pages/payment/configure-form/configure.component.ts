import { Component, OnInit } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { ErrorService } from '../../shared/services/error.service';
// import { ConfigService } from '../../shared/services/config.service';
import { ToastrService } from 'ngx-toastr';
let moneyorder = require('../services/moneyorder.json');
let beanStreamData = require('../services/beanstream.json');
let stripeData = require('../services/stripe.json');
let paytmData = require('../services/paytm.json');
// Offline payment to the pharmacy (ADR 0008): only Enabled and Default.
let codData = require('../services/cod.json');
let payAtPharmacyData = require('../services/payatpharmacy.json');

import { PaymentService } from '../services/payment.service';
import { NbDateAdapterService } from '@nebular/theme';
import { buildQuillModules, quillHtmlValueGetter } from '../../shared/editor/quill-config';
@Component({
    selector: 'ngx-payment-configure',
    templateUrl: './configure.component.html',
    styleUrls: ['./configure.component.scss'],
    standalone: false,
})
export class ConfigureComponent implements OnInit {

  active = '';
  error: any;
  formData: Array<any> = [];
  loadingList: boolean = false;
  paymentType: any;
  paymentData: any;
  editorConfig = buildQuillModules();
  htmlValueGetter = quillHtmlValueGetter;
  constructor(
    private paymentService: PaymentService,
    private toastr: ToastrService,
    private router: Router,
    private errorService: ErrorService,
    private activatedRoute: ActivatedRoute,

  ) {
    // this.getCountry();
    // this.getLanguages();
  }
  ngOnInit() {
    this.error = null;
    let paymenttype = this.activatedRoute.snapshot.paramMap.get('id');
     this.paymentType=paymenttype;

    this.formData = [];

    if (paymenttype == 'moneyorder') {
      this.formData = moneyorder;
      this.paymentType = 'Money Order';
    } else if (paymenttype == 'beanstream') {
      this.formData = beanStreamData;
      this.paymentType = 'Beanstream';
    } else if (paymenttype == 'stripe') {
      this.formData = stripeData;
      this.paymentType = 'Stripe';
    } else if (paymenttype == 'paytm') {
      this.formData = paytmData;
      this.paymentType = 'Paytm';
    } else if (paymenttype == 'cod') {
      this.formData = codData;
      this.paymentType = 'Cash on delivery';
    } else if (paymenttype == 'payatpharmacy') {
      this.formData = payAtPharmacyData;
      this.paymentType = 'Pay at the pharmacy';
    }
    this.getPaymentConfigureDetails(paymenttype);
  }
  getPaymentConfigureDetails(type) {

    this.loadingList = true;
    this.paymentService.getPaymentModulesDetails(type)
      .subscribe(data => {
        this.loadingList = false;
        this.paymentData = data;
        if(data!=null && this.paymentData.length==0) {

        }
        this.setConfigureData();
      }, error => {
        if(error.status === 404) {// payment not found
          this.error = error;
          this.errorService.error('ERROR.SYSTEM_ERROR_TEXT', 404);
        } else {
          this.errorService.error('ERROR.SYSTEM_ERROR_TEXT', 500);
        }
        this.loadingList = false;
      });
  }

  setConfigureData() {
    console.log(JSON.stringify(this.formData));
    this.formData.map(async (value, i) => {
      console.log('Value of i ' + i);
      console.log('Value of value ' + value);
      if (value.type == 'radio') {
        let varType = Array.isArray(this.paymentData[value.objectKey][value.name]);
        this.formData[i].value = varType ? this.paymentData[value.objectKey][value.name][0] : this.paymentData[value.objectKey][value.name];
      } else if (value.type == 'groupcheckbox') {
        if (value.objectKey == '') {
        } else {
          this.paymentData[value.objectKey][value.name].map((option) => {
            let a = value.optionData.findIndex((a) => a.value === option);
            value.optionData[a].checked = true;
          });
        }
      } else {
        this.formData[i].value = value.objectKey == '' ? this.paymentData[value.name] : this.paymentData[value.objectKey][value.name];
      }
    });
  }
  save() {
    let paymenttype = this.activatedRoute.snapshot.paramMap.get('id');
    console.log(this.formData);
    let param: any = {};
    this.formData.map((value) => {
      param[value.name] = value.value;
    });
    // console.log(param)
    let body: any = {};
    if (paymenttype == 'stripe') {
      body = { 'code': paymenttype, 'active': param.active, 'defaultSelected': param.defaultSelected, 'integrationKeys': { 'publishableKey': param.publishableKey, 'secretKey': param.secretKey, 'transaction': param.transaction }, 'integrationOptions': null };
    } else if (paymenttype == 'moneyorder') {
      body = { 'code': paymenttype, 'active': param.active, 'defaultSelected': param.defaultSelected, 'integrationKeys': { 'address': param.address }, 'integrationOptions': null };
    } else if (paymenttype == 'beanstream') {
      body = { 'code': paymenttype, 'active': param.active, 'defaultSelected': param.defaultSelected, 'integrationKeys': { 'merchantid': param.merchantid, 'username': param.username, 'password': param.password, 'transaction': param.transaction }, 'integrationOptions': null };
    } else if (paymenttype == 'cod' || paymenttype == 'payatpharmacy') {
      body = { 'code': paymenttype, 'active': param.active, 'defaultSelected': param.defaultSelected, 'integrationKeys': {}, 'integrationOptions': null };
    }
    this.savePayment(body);
  }
  savePayment(param) {
    this.paymentService.savePayment(param)
      .subscribe(data => {
        // console.log(data);
        this.loadingList = false;
        this.toastr.success('Payment data has been configured successfully.');
        // this.goToback()
      }, error => {
        this.toastr.error('Payment data configured has been failed.');
        this.loadingList = false;
      });
  }

  goBack() {
    this.router.navigate(['pages/payment/methods']);
  }
}
