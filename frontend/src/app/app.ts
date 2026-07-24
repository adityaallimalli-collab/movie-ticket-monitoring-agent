import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { MovieTrackingService, MovieTrackingResponse, MovieTrackingRequest } from './services/movie-tracking.service';
import { AuditLogService, NotificationLogResponse, TrackingCheckLogResponse } from './services/audit-log.service';
import { AuthService } from './services/auth.service';
import { catchError, of } from 'rxjs';

@Component({
  selector: 'app-root',
  imports: [CommonModule, FormsModule],
  templateUrl: './app.html',
  styleUrl: './app.css',
})
export class App implements OnInit {
  private trackingService = inject(MovieTrackingService);
  private auditLogService = inject(AuditLogService);

  // App state
  trackings = signal<MovieTrackingResponse[]>([]);
  checks = signal<TrackingCheckLogResponse[]>([]);
  notifications = signal<NotificationLogResponse[]>([]);
  
  apiBaseUrl = signal('http://localhost:8080');
  apiStatus = signal<'connected' | 'disconnected' | 'checking'>('checking');
  
  // Tabs: 'checks' | 'notifications'
  activeTab = signal<'checks' | 'notifications'>('checks');

  // Form Modal state
  isModalOpen = signal(false);
  isEditing = signal(false);
  editingId: number | null = null;

  // Form values
  formMovieName = '';
  formLocation = '';
  formProvider = 'BOOKMYSHOW';
  formTheatre = '';
  formShowTime = '';
  formSeats = '';
  formInterval = 300;

  // AI Prompt bar state
  aiPrompt = '';

  // Status alerts/notifications in UI
  uiAlert = signal<{ type: 'success' | 'error'; message: string } | null>(null);

  // In-app inline confirmations to avoid native browser confirm popup focus conflicts
  pendingCancelId = signal<number | null>(null);
  pendingDeleteId = signal<number | null>(null);

  // Authentication state
  public authService = inject(AuthService);
  authEmail = '';
  authPassword = '';
  authName = '';
  authTelegramId = '';
  isRegisterMode = signal(false);
  isProfileModalOpen = signal(false);

  ngOnInit(): void {
    const savedUrl = localStorage.getItem('api_base_url');
    if (savedUrl) {
      this.apiBaseUrl.set(savedUrl);
    } else {
      // Default to checking window origin fallback
      this.apiBaseUrl.set(this.trackingService.getApiBaseUrl());
    }
    this.refreshAll();
  }

  updateApiUrl(newUrl: string): void {
    this.apiBaseUrl.set(newUrl);
    this.trackingService.setApiBaseUrl(newUrl);
    this.showUiAlert('success', `API backend URL updated to: ${newUrl}`);
    this.refreshAll();
  }

  showUiAlert(type: 'success' | 'error', message: string): void {
    this.uiAlert.set({ type, message });
    setTimeout(() => {
      this.uiAlert.set(null);
    }, 4000);
  }

  refreshAll(): void {
    if (!this.authService.isLoggedIn()) {
      this.apiStatus.set('connected');
      return;
    }
    this.apiStatus.set('checking');
    this.loadTrackings();
    this.loadAuditLogs();
  }

  loadTrackings(): void {
    this.trackingService.findAll().pipe(
      catchError(err => {
        this.apiStatus.set('disconnected');
        this.showUiAlert('error', 'Could not fetch tracking preferences. Check if backend server is running.');
        return of([]);
      })
    ).subscribe(data => {
      this.trackings.set(data);
      if (this.apiStatus() === 'checking') {
        this.apiStatus.set('connected');
      }
    });
  }

  loadAuditLogs(): void {
    this.auditLogService.findAllChecks().pipe(
      catchError(() => of([]))
    ).subscribe(data => {
      // Sort reverse chronological
      this.checks.set(data.sort((a, b) => new Date(b.checkedAt).getTime() - new Date(a.checkedAt).getTime()));
    });

    this.auditLogService.findAllNotifications().pipe(
      catchError(() => of([]))
    ).subscribe(data => {
      // Sort reverse chronological
      this.notifications.set(data.sort((a, b) => new Date(b.sentAt).getTime() - new Date(a.sentAt).getTime()));
    });
  }

  // Open Form modal
  openAddModal(): void {
    this.isEditing.set(false);
    this.editingId = null;
    this.formMovieName = '';
    this.formLocation = '';
    this.formProvider = 'BOOKMYSHOW';
    this.formTheatre = '';
    this.formShowTime = '';
    this.formSeats = '';
    this.formInterval = 300;
    this.isModalOpen.set(true);
  }

  openEditModal(tracking: MovieTrackingResponse): void {
    this.isEditing.set(true);
    this.editingId = tracking.id;
    this.formMovieName = tracking.movieName;
    this.formLocation = tracking.location;
    this.formProvider = tracking.ticketProvider;
    this.formTheatre = tracking.preferredTheatre || '';
    this.formShowTime = tracking.preferredShowTime || '';
    this.formSeats = tracking.preferredSeats || '';
    this.formInterval = tracking.checkIntervalSeconds;
    this.isModalOpen.set(true);
  }

  closeModal(): void {
    this.isModalOpen.set(false);
  }

  saveTracking(): void {
    if (!this.formMovieName.trim() || !this.formLocation.trim()) {
      this.showUiAlert('error', 'Movie Name and Location are required!');
      return;
    }

    const payload: MovieTrackingRequest = {
      movieName: this.formMovieName.trim(),
      location: this.formLocation.trim(),
      ticketProvider: this.formProvider,
      preferredTheatre: this.formTheatre.trim() || undefined,
      preferredShowTime: this.formShowTime.trim() || undefined,
      preferredSeats: this.formSeats.trim() || undefined,
      checkIntervalSeconds: this.formInterval
    };

    if (this.isEditing() && this.editingId !== null) {
      this.trackingService.update(this.editingId, payload).subscribe({
        next: () => {
          this.showUiAlert('success', `Tracking preference updated successfully!`);
          this.closeModal();
          this.refreshAll();
        },
        error: (err) => {
          this.showUiAlert('error', `Failed to update: ${err.error?.message || err.message}`);
        }
      });
    } else {
      this.trackingService.create(payload).subscribe({
        next: () => {
          this.showUiAlert('success', `Created tracking preference for "${payload.movieName}"`);
          this.closeModal();
          this.refreshAll();
        },
        error: (err) => {
          this.showUiAlert('error', `Failed to create: ${err.error?.message || err.message}`);
        }
      });
    }
  }

  createFromAiPrompt(): void {
    if (!this.aiPrompt.trim()) {
      this.showUiAlert('error', 'Please enter a natural language prompt!');
      return;
    }

    const promptText = this.aiPrompt.trim();
    this.trackingService.createFromPrompt(promptText).subscribe({
      next: (res) => {
        this.showUiAlert('success', `✨ AI created tracking for "${res.movieName}" in ${res.location}`);
        this.aiPrompt = '';
        this.refreshAll();
      },
      error: (err) => {
        this.showUiAlert('error', `AI Parsing failed: ${err.error?.message || err.message}`);
      }
    });
  }

  pauseTracking(id: number): void {
    this.trackingService.pause(id).subscribe({
      next: () => {
        this.showUiAlert('success', 'Monitoring paused.');
        this.refreshAll();
      },
      error: (err) => this.showUiAlert('error', `Failed to pause: ${err.message}`)
    });
  }

  resumeTracking(id: number): void {
    this.trackingService.resume(id).subscribe({
      next: () => {
        this.showUiAlert('success', 'Monitoring resumed.');
        this.refreshAll();
      },
      error: (err) => this.showUiAlert('error', `Failed to resume: ${err.message}`)
    });
  }

  confirmCancel(id: number): void {
    this.pendingCancelId.set(id);
    this.pendingDeleteId.set(null);
  }

  cancelTracking(id: number): void {
    this.trackingService.cancel(id).subscribe({
      next: () => {
        this.showUiAlert('success', 'Monitoring cancelled.');
        this.pendingCancelId.set(null);
        this.refreshAll();
      },
      error: (err) => this.showUiAlert('error', `Failed to cancel: ${err.message}`)
    });
  }

  confirmDelete(id: number): void {
    this.pendingDeleteId.set(id);
    this.pendingCancelId.set(null);
  }

  deleteTracking(id: number): void {
    this.trackingService.delete(id).subscribe({
      next: () => {
        this.showUiAlert('success', 'Tracking deleted permanently.');
        this.pendingDeleteId.set(null);
        this.refreshAll();
      },
      error: (err) => this.showUiAlert('error', `Failed to delete: ${err.message}`)
    });
  }

  clearConfirmations(): void {
    this.pendingCancelId.set(null);
    this.pendingDeleteId.set(null);
  }

  login(): void {
    if (!this.authEmail.trim() || !this.authPassword.trim()) {
      this.showUiAlert('error', 'Please enter email and password!');
      return;
    }
    this.authService.login({ email: this.authEmail.trim(), password: this.authPassword.trim() }).subscribe({
      next: () => {
        this.showUiAlert('success', 'Logged in successfully!');
        this.authPassword = '';
        this.refreshAll();
      },
      error: (err) => {
        this.showUiAlert('error', `Login failed: ${err.error?.message || err.message}`);
      }
    });
  }

  register(): void {
    if (!this.authName.trim() || !this.authEmail.trim() || !this.authPassword.trim()) {
      this.showUiAlert('error', 'Name, email, and password are required!');
      return;
    }
    const payload = {
      name: this.authName.trim(),
      email: this.authEmail.trim(),
      password: this.authPassword.trim(),
      telegramChatId: this.authTelegramId.trim() || undefined
    };
    this.authService.register(payload).subscribe({
      next: () => {
        this.showUiAlert('success', 'Account registered successfully!');
        this.authPassword = '';
        this.refreshAll();
      },
      error: (err) => {
        this.showUiAlert('error', `Registration failed: ${err.error?.message || err.message}`);
      }
    });
  }

  logout(): void {
    this.authService.logout();
    this.showUiAlert('success', 'Logged out successfully.');
    this.refreshAll();
  }

  openProfileModal(): void {
    this.authService.getProfile().subscribe({
      next: (profile) => {
        this.authName = profile.name;
        this.authTelegramId = profile.telegramChatId || '';
        this.isProfileModalOpen.set(true);
      },
      error: (err) => this.showUiAlert('error', `Could not fetch profile: ${err.message}`)
    });
  }

  closeProfileModal(): void {
    this.isProfileModalOpen.set(false);
  }

  saveProfile(): void {
    if (!this.authName.trim()) {
      this.showUiAlert('error', 'Name cannot be empty!');
      return;
    }
    this.authService.updateProfile({ name: this.authName.trim(), telegramChatId: this.authTelegramId.trim() || undefined }).subscribe({
      next: () => {
        this.showUiAlert('success', 'Profile updated successfully!');
        this.closeProfileModal();
      },
      error: (err) => this.showUiAlert('error', `Failed to update profile: ${err.message}`)
    });
  }
}
