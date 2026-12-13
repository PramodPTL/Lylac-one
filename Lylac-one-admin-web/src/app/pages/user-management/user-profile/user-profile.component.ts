import { Component, OnInit } from '@angular/core';
import { FormBuilder, UntypedFormGroup, Validators } from '@angular/forms';
import { UserService } from '../../shared/services/user.service';
import { User } from '../../shared/models/user';

@Component({
    selector: 'ngx-user-profile',
    templateUrl: './user-profile.component.html',
    styleUrls: ['./user-profile.component.scss'],
    standalone: false,
})
export class UserProfileComponent implements OnInit {
  form?: UntypedFormGroup;
  user?: User;
  loading = false;

  constructor(
    private userService: UserService,
  ) {
  }

  ngOnInit() {
    this.loading = true;
    this.userService.getUserProfile()
      .subscribe(user => {
        this.user = user;
        this.loading = false;
      });
  }

}
