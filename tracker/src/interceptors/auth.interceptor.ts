import { HttpErrorResponse, HttpInterceptorFn } from "@angular/common/http";
import { inject } from "@angular/core";
import { Router } from "@angular/router";
import { catchError, throwError } from "rxjs";
import { AuthResponse } from "../interface/dtos/auth-response";

// Corrupt localStorage used to make JSON.parse throw on *every* request (including register)
function readToken(): string | null {
    try {
        const raw = localStorage.getItem('user');
        if (!raw) return null;
        return (JSON.parse(raw) as AuthResponse).token || null;
    } catch {
        return null;
    }
}

export const authInterceptor : HttpInterceptorFn = (req,next) =>{
    if(req.url.includes('/auth/login') || req.url.includes('/auth/register')){
        return next(req);
    }
    const router = inject(Router);
    const token = readToken();
    const authReq = token
        ? req.clone({ setHeaders: { Authorization: `Bearer ${token}` } })
        : req;

    return next(authReq).pipe(
        catchError((err: unknown) => {
            // Expired/invalid token: clear it and send the user back to login
            if (err instanceof HttpErrorResponse && err.status === 401 && token) {
                localStorage.removeItem('user');
                router.navigate(['/auth/login']);
            }
            return throwError(() => err);
        })
    );
}
