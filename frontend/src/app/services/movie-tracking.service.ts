import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

export interface MovieTrackingRequest {
  movieName: string;
  location: string;
  ticketProvider?: string;
  preferredTheatre?: string;
  preferredShowTime?: string;
  preferredSeats?: string;
  checkIntervalSeconds?: number;
}

export interface MovieTrackingResponse {
  id: number;
  movieName: string;
  location: string;
  ticketProvider: string;
  preferredTheatre?: string;
  preferredShowTime?: string;
  preferredSeats?: string;
  status: string;
  bookingUrl?: string;
  lastCheckedAt?: string;
  lastError?: string;
  createdAt: string;
  updatedAt: string;
  checkIntervalSeconds: number;
  consecutiveFailures: number;
}

@Injectable({
  providedIn: 'root'
})
export class MovieTrackingService {
  private http = inject(HttpClient);

  // Define your production Render backend URL here
  private readonly PRODUCTION_BACKEND_URL = 'https://movie-ticket-backend-pw01.onrender.com';

  getApiBaseUrl(): string {
    const saved = localStorage.getItem('api_base_url');
    if (saved) return saved;

    // Auto-detect local development environment
    if (typeof window !== 'undefined') {
      const hostname = window.location.hostname;
      if (hostname === 'localhost' || hostname === '127.0.0.1') {
        return 'http://localhost:8080';
      }
    }

    // Default to the cloud database/backend on Render
    return this.PRODUCTION_BACKEND_URL;
  }

  setApiBaseUrl(url: string): void {
    localStorage.setItem('api_base_url', url.trim());
  }

  findAll(): Observable<MovieTrackingResponse[]> {
    return this.http.get<MovieTrackingResponse[]>(`${this.getApiBaseUrl()}/api/trackings`);
  }

  findById(id: number): Observable<MovieTrackingResponse> {
    return this.http.get<MovieTrackingResponse>(`${this.getApiBaseUrl()}/api/trackings/${id}`);
  }

  create(request: MovieTrackingRequest): Observable<MovieTrackingResponse> {
    return this.http.post<MovieTrackingResponse>(`${this.getApiBaseUrl()}/api/trackings`, request);
  }

  createFromPrompt(prompt: string): Observable<MovieTrackingResponse> {
    return this.http.post<MovieTrackingResponse>(`${this.getApiBaseUrl()}/api/trackings/ai-create`, { prompt });
  }

  update(id: number, request: MovieTrackingRequest): Observable<MovieTrackingResponse> {
    return this.http.put<MovieTrackingResponse>(`${this.getApiBaseUrl()}/api/trackings/${id}`, request);
  }

  pause(id: number): Observable<MovieTrackingResponse> {
    return this.http.patch<MovieTrackingResponse>(`${this.getApiBaseUrl()}/api/trackings/${id}/pause`, {});
  }

  resume(id: number): Observable<MovieTrackingResponse> {
    return this.http.patch<MovieTrackingResponse>(`${this.getApiBaseUrl()}/api/trackings/${id}/resume`, {});
  }

  cancel(id: number): Observable<MovieTrackingResponse> {
    return this.http.patch<MovieTrackingResponse>(`${this.getApiBaseUrl()}/api/trackings/${id}/cancel`, {});
  }

  delete(id: number): Observable<void> {
    return this.http.delete<void>(`${this.getApiBaseUrl()}/api/trackings/${id}`);
  }
}
