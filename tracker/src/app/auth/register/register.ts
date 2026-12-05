import { Component, inject } from '@angular/core';
import { FormBuilder,ReactiveFormsModule,Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { passwordMatchValidator } from '../../validators/password-match-validator';
import { AuthService } from '../../../services/auth.service';
import { RegisterRequest } from '../../../interface/dtos/register-request';
import { ToastService } from '../../../services/toast.service';
import { HttpErrorResponse } from '@angular/common/http';

@Component({
  selector: 'app-register',
  imports: [
    ReactiveFormsModule,
    RouterLink
  ],
  templateUrl: './register.html',
  styleUrl: './register.css'
})
export class Register {
  formbuilder = inject(FormBuilder)
  router = inject(Router)
  authService = inject(AuthService)
  toastService = inject(ToastService)
  registerForm = this.formbuilder.group({
    name: ['', Validators.required],
    userName:['',[Validators.required, Validators.maxLength(50)]],
    email: ['', [Validators.required, Validators.email]],
    password: ['', [Validators.required,Validators.minLength(6)]],
    confirmPassword:['',Validators.required]
  },{
    validators: [passwordMatchValidator('password','confirmPassword')]
  });

  get name(){
    return this.registerForm.get('name');
  }
  get userName(){
    return this.registerForm.get('userName');
  }
  get email(){
    return this.registerForm.get('email');
  }
  get password(){
    return this.registerForm.get('password');
  }
  get confirmPassword(){
    return this.registerForm.get('confirmPassword');
  }

  registerUser(){
    if(this.registerForm.valid){
      const user:RegisterRequest = {
        name : this.name?.value?.trim()!,
        userName:this.userName?.value?.trim()!,
        email: this.email?.value?.trim().toLowerCase()!,
        password: this.password?.value!
      };
      this.authService.register(user).subscribe({
        next:() => {
          this.toastService.success("User registered");
          this.router.navigate(['/auth/login']);
        },
        error:(err:HttpErrorResponse) => {
          if(err.error?.message){
            this.toastService.error(err.error.message);
          }
          else if(err.error?.errors){
            // ASP.NET model-validation (400) responses use { errors: { field: [msg] } }
            const first = Object.values(err.error.errors as Record<string,string[]>)[0]?.[0];
            this.toastService.error(first ?? "Please check the form and try again");
          }
          else if(err.status === 0){
            this.toastService.error("Cannot reach the server. Is the API running?");
          }
          else{
            this.toastService.error("Unexpected error occurred");
          }
        }
      });
    }
  }
}
