import { DatePipe } from '@angular/common';
import { Component, OnDestroy, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { Subject, catchError, of, switchMap, takeUntil, timer } from 'rxjs';
import { describeError } from '../../core/api-error';
import { AuthService } from '../../core/auth.service';
import { ConversationMessage, AssistanceRequest, Intervention } from '../../core/models';
import { InterventionApi } from '../../core/intervention.service';
import { MessagingApi } from '../../core/messaging.service';
import { RequestApi } from '../../core/request.service';
import { SessionService } from '../../core/session.service';
import { ReportModalComponent } from '../../shared/report-modal.component';

@Component({
  selector: 'app-conversation',
  standalone: true,
  imports: [DatePipe, FormsModule, RouterLink, ReportModalComponent],
  template: `
    <div class="container page">
      <a [routerLink]="backLink" class="back">Back</a>
      <div class="page-head">
        <div>
          <h1>Help conversation</h1>
          @if (request(); as item) {
            <p class="muted">{{ item.title }} · {{ item.location }}</p>
          }
        </div>
        @if (auth.isAuthenticated() && intervention()?.requestId) {
          <button type="button" class="btn btn-ghost is-danger btn-sm" (click)="reportOpen.set(true)">
            Report request
          </button>
        }
      </div>
      @if (error()) {
        <div class="notice notice-error" role="alert">{{ error() }}</div>
      }
      @if (loading()) {
        <div class="card card-pad"><p>Loading conversation...</p></div>
      } @else if (intervention() && !error()) {
        <section class="card conversation">
          <div class="messages" aria-live="polite">
            @if (messages().length === 0) {
              <p class="muted empty">No messages yet. Send a message to coordinate the help.</p>
            }
            @for (message of messages(); track message.id) {
              <article class="bubble" [class.mine]="message.senderRole === (role === 'volunteer' ? 'VOLUNTEER' : 'BENEFICIARY')">
                <strong>{{ message.senderRole === (role === 'volunteer' ? 'VOLUNTEER' : 'BENEFICIARY') ? 'You' : message.senderRole === 'VOLUNTEER' ? 'Volunteer' : 'Beneficiary' }}</strong>
                <p>{{ message.body }}</p>
                <time>{{ message.sentAt | date: 'd MMM y, HH:mm' }}</time>
              </article>
            }
          </div>
          <form class="composer" (ngSubmit)="send()">
            <label class="sr-only" for="message-body">Message</label>
            <textarea id="message-body" class="input" name="body" rows="3"
                      [(ngModel)]="draft" maxlength="2000" required
                      placeholder="Write a message..."></textarea>
            <button type="submit" class="btn btn-primary"
                    [disabled]="sending() || !draft.trim()">
              {{ sending() ? 'Sending...' : 'Send message' }}
            </button>
          </form>
        </section>
      }

      @if (intervention(); as activeIntervention) {
        <app-report-modal
          [open]="reportOpen()"
          targetType="REQUEST"
          [targetId]="activeIntervention.requestId"
          [targetLabel]="request()?.title ?? 'Help request'"
          (closed)="reportOpen.set(false)" />
      }
    </div>
  `,
  styles: [`
    .conversation { overflow: hidden; }
    .messages { min-height: 260px; max-height: 55vh; overflow-y: auto; padding: 1.25rem; display: flex; flex-direction: column; gap: .8rem; }
    .empty { margin: auto; }
    .bubble { align-self: flex-start; max-width: min(80%, 620px); background: var(--bg); border-radius: 14px 14px 14px 3px; padding: .8rem 1rem; }
    .bubble.mine { align-self: flex-end; background: var(--teal-tint); border-radius: 14px 14px 3px 14px; }
    .bubble p { margin: .3rem 0; white-space: pre-wrap; overflow-wrap: anywhere; }
    .bubble time { font-size: .75rem; color: var(--muted); }
    .composer { border-top: 1px solid var(--line); padding: 1rem; display: grid; gap: .7rem; }
    .composer button { justify-self: end; }
  `]
})
export class ConversationComponent implements OnInit, OnDestroy {
  private readonly route = inject(ActivatedRoute);
  readonly auth = inject(AuthService);
  private readonly session = inject(SessionService);
  private readonly messaging = inject(MessagingApi);
  private readonly interventionApi = inject(InterventionApi);
  private readonly requestApi = inject(RequestApi);
  private readonly destroy$ = new Subject<void>();

  readonly interventionId = this.route.snapshot.paramMap.get('id')!;
  readonly role = this.route.snapshot.queryParamMap.get('role') === 'volunteer'
    ? 'volunteer' : 'beneficiary';
  readonly participantKey = this.role === 'volunteer'
    ? this.session.volunteerKey() : this.session.beneficiaryKey();
  readonly backLink = this.role === 'volunteer' ? ['/volunteer/offers'] : ['/beneficiary/requests'];
  readonly intervention = signal<Intervention | null>(null);
  readonly request = signal<AssistanceRequest | null>(null);
  readonly messages = signal<ConversationMessage[]>([]);
  readonly loading = signal(true);
  readonly sending = signal(false);
  readonly error = signal<string | null>(null);
  readonly reportOpen = signal(false);
  draft = '';

  ngOnInit(): void {
    if (!this.participantKey) {
      this.error.set('This browser does not have the participant key for this conversation.');
      this.loading.set(false);
      return;
    }
    this.interventionApi.getById(this.interventionId).pipe(
      switchMap(intervention => {
        this.intervention.set(intervention);
        return this.requestApi.getById(intervention.requestId);
      }),
      catchError(err => {
        this.error.set(describeError(err, 'offer'));
        this.loading.set(false);
        return of(null);
      })
    ).subscribe(request => {
      if (!request) return;
      this.request.set(request);
      this.loading.set(false);
      timer(0, 4000).pipe(
        switchMap(() => this.messaging.getMessages(this.interventionId, this.participantKey)),
        takeUntil(this.destroy$)
      ).subscribe({
        next: messages => {
          this.messages.set(messages);
          this.error.set(null);
        },
        error: err => this.error.set(describeError(err, 'offer'))
      });
    });
  }

  send(): void {
    const body = this.draft.trim();
    if (!body || this.sending() || !this.participantKey) return;
    this.sending.set(true);
    this.messaging.sendMessage(this.interventionId, this.participantKey, body).subscribe({
      next: () => {
        this.draft = '';
        this.sending.set(false);
        this.error.set(null);
        this.loadMessages();
      },
      error: err => {
        this.sending.set(false);
        this.error.set(describeError(err, 'offer'));
      }
    });
  }

  ngOnDestroy(): void {
    this.destroy$.next();
    this.destroy$.complete();
  }

  private loadMessages(): void {
    if (!this.participantKey) return;
    this.messaging.getMessages(this.interventionId, this.participantKey).subscribe({
      next: messages => this.messages.set(messages),
      error: err => this.error.set(describeError(err, 'offer'))
    });
  }
}
