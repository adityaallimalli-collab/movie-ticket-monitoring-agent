import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

export interface NotificationLogResponse {
  id: number;
  trackingId: number;
  movieName: string;
  sentAt: string;
  status: string;
  message: string;
  errorMessage?: string;
}

export interface TrackingCheckLogResponse {
  id: number;
  trackingId: number;
  movieName: string;
  checkedAt: string;
  status: string;
  bookingUrl?: string;
  message?: string;
  errorMessage?: string;
}

@Injectable({
  providedIn: 'root'
})
export class AuditLogService {
  private http = inject(HttpClient);

  private readonly PRODUCTION_BACKEND_URL = 'https://movie-ticket-backend-pw01.onrender.com';

  private getApiBaseUrl(): string {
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

  // Notification logs
  findAllNotifications(): Observable<NotificationLogResponse[]> {
    return this.http.get<NotificationLogResponse[]>(`${this.getApiBaseUrl()}/api/notifications`);
  }

  findNotificationsByTrackingId(trackingId: number): Observable<NotificationLogResponse[]> {
    return this.http.get<NotificationLogResponse[]>(`${this.getApiBaseUrl()}/api/trackings/${trackingId}/notifications`);
  }

  // Checking logs
  findAllChecks(): Observable<TrackingCheckLogResponse[]> {
    return this.http.get<TrackingCheckLogResponse[]>(`${this.getApiBaseUrl()}/api/checks`);
  }

  findChecksByTrackingId(trackingId: number): Observable<TrackingCheckLogResponse[]> {
    return this.http.get<TrackingCheckLogResponse[]>(`${this.getApiBaseUrl()}/api/trackings/${trackingId}/checks`);
  }
}
