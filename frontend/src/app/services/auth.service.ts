import { Injectable, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, tap } from 'rxjs';

export interface AuthResponse {
  token: string;
  email: string;
  name: string;
}

export interface UserProfile {
  id: number;
  name: string;
  email: string;
  telegramChatId?: string;
}

@Injectable({
  providedIn: 'root'
})
export class AuthService {
  private http = inject(HttpClient);

  // Expose current user details reactively via Signals
  currentUser = signal<{ email: string; name: string } | null>(null);

  constructor() {
    const email = localStorage.getItem('auth_email');
    const name = localStorage.getItem('auth_name');
    const token = localStorage.getItem('auth_token');
    if (email && name && token) {
      this.currentUser.set({ email, name });
    }
  }

  private readonly PRODUCTION_BACKEND_URL = 'https://movie-ticket-backend-pw01.onrender.com';

  getApiBaseUrl(): string {
    const saved = localStorage.getItem('api_base_url');
    if (saved) return saved;

    if (typeof window !== 'undefined') {
      const hostname = window.location.hostname;
      if (hostname === 'localhost' || hostname === '127.0.0.1') {
        return 'http://localhost:8080';
      }
    }

    return this.PRODUCTION_BACKEND_URL;
  }

  isLoggedIn(): boolean {
    return this.currentUser() !== null;
  }

  login(credentials: { email: string; password?: string }): Observable<AuthResponse> {
    return this.http.post<AuthResponse>(`${this.getApiBaseUrl()}/api/auth/login`, credentials).pipe(
      tap(res => this.handleAuthSuccess(res))
    );
  }

  register(userData: any): Observable<AuthResponse> {
    return this.http.post<AuthResponse>(`${this.getApiBaseUrl()}/api/auth/register`, userData).pipe(
      tap(res => this.handleAuthSuccess(res))
    );
  }

  getProfile(): Observable<UserProfile> {
    return this.http.get<UserProfile>(`${this.getApiBaseUrl()}/api/auth/me`);
  }

  updateProfile(profileData: { name: string; telegramChatId?: string }): Observable<UserProfile> {
    return this.http.put<UserProfile>(`${this.getApiBaseUrl()}/api/auth/me`, profileData).pipe(
      tap(user => {
        localStorage.setItem('auth_name', user.name);
        const current = this.currentUser();
        if (current) {
          this.currentUser.set({ ...current, name: user.name });
        }
      })
    );
  }

  logout(): void {
    localStorage.removeItem('auth_token');
    localStorage.removeItem('auth_email');
    localStorage.removeItem('auth_name');
    this.currentUser.set(null);
  }

  private handleAuthSuccess(res: AuthResponse): void {
    localStorage.setItem('auth_token', res.token);
    localStorage.setItem('auth_email', res.email);
    localStorage.setItem('auth_name', res.name);
    this.currentUser.set({ email: res.email, name: res.name });
  }
}
