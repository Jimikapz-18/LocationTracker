import { Component, inject, OnInit } from '@angular/core';
import { ToastConfig, ToastService } from '../../../../services/toast.service';

@Component({
  selector: 'app-toast',
  imports: [],
  templateUrl: './toast.html',
  styleUrl: './toast.css'
})
export class Toast implements OnInit {
  toastService = inject(ToastService);
  toastConfig: ToastConfig | null = null;
  private hideTimer?: ReturnType<typeof setTimeout>;

  ngOnInit(): void {
    this.toastService.toastState$.subscribe(config => {
      this.toastConfig = config;
      // Reset the timer so an earlier toast's timeout doesn't hide a newer toast early
      clearTimeout(this.hideTimer);
      this.hideTimer = setTimeout(() => { this.toastConfig = null; }, 3200);
    });
  }
}
