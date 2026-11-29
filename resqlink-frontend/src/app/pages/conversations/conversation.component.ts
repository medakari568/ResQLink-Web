import { DatePipe } from '@angular/common';
import { Component, ElementRef, OnDestroy, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { Subject, catchError, of, switchMap, takeUntil, timer } from 'rxjs';
import { describeError } from '../../core/api-error';
import { AuthService } from '../../core/auth.service';
import { AssistanceRequest, ConversationMessage, Intervention, categoryMeta } from '../../core/models';
import { InterventionApi } from '../../core/intervention.service';
import { MessagingApi } from '../../core/messaging.service';
import { MotionService, MotionSession } from '../../core/motion.service';
import { RequestApi } from '../../core/request.service';
import { SessionService } from '../../core/session.service';
import { CategoryIconComponent } from '../../shared/category-icon.component';
import { ReportModalComponent } from '../../shared/report-modal.component';
import { StatusBadgeComponent } from '../../shared/status-badge.component';

@Component({
  selector: 'app-conversation',
  standalone: true,
  imports: [DatePipe, FormsModule, RouterLink, ReportModalComponent, CategoryIconComponent, StatusBadgeComponent],
  template: `
    <div class="container page">
      <a [routerLink]="backLink" class="back">
        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
          <path d="M15 18l-6-6 6-6" />
        </svg>
        <span>Back</span>
      </a>

      <div class="page-head">
        <div>
          <span class="eyebrow">Direct coordination</span>
          <h1>Help conversation</h1>
          @if (request(); as item) {
            <p class="muted">{{ item.title }} · {{ item.location }}</p>
          }
        </div>
      </div>

      @if (error()) {
        <div class="notice notice-error err-banner" role="alert">{{ error() }}</div>
      }

      @if (loading()) {
        <div class="card card-pad" aria-busy="true">
          <div class="skeleton s1"></div>
          <div class="skeleton s2"></div>
          <div class="skeleton s3"></div>
        </div>
      } @else if (intervention() && !error()) {
        @let activeIntervention = intervention()!;
        <div class="chat-layout">
          <section class="card chat-panel" aria-label="Conversation messages">
            <header class="chat-head">
              <div class="participant">
                <span class="avatar" aria-hidden="true">{{ role === 'volunteer' ? 'B' : 'V' }}</span>
                <div>
                  <h2>{{ role === 'volunteer' ? 'Beneficiary' : 'Volunteer' }}</h2>
                  <p class="muted">You are messaging as {{ role === 'volunteer' ? 'Volunteer' : 'Beneficiary' }}</p>
                </div>
              </div>
              <span class="live-pill">
                <span class="live-dot" aria-hidden="true"></span>
                Live updates
              </span>
            </header>

            <div class="messages" aria-live="polite">
              @if (messages().length === 0) {
                <div class="empty">
                  <p>No messages yet.</p>
                  <span class="muted">Send a message below to coordinate the help.</span>
                </div>
              }
              @for (message of messages(); track message.id) {
                @let isMine = message.senderRole === (role === 'volunteer' ? 'VOLUNTEER' : 'BENEFICIARY');
                <article class="bubble" [class.mine]="isMine">
                  <div class="bubble-top">
                    <strong>{{ isMine ? 'You' : message.senderRole === 'VOLUNTEER' ? 'Volunteer' : 'Beneficiary' }}</strong>
                    <time>{{ message.sentAt | date: 'd MMM, HH:mm' }}</time>
                  </div>
                  <p>{{ message.body }}</p>
                </article>
              }
            </div>

            <form class="composer" (ngSubmit)="send()">
              <label class="sr-only" for="message-body">Message</label>
              <textarea id="message-body" class="input composer-input" name="body" rows="2"
                        [(ngModel)]="draft" maxlength="2000" required
                        placeholder="Write a clear message to coordinate timing or location..."></textarea>
              <div class="composer-bar">
                <span class="hint">{{ draft.length }}/2000</span>
                <button type="submit" class="btn btn-primary"
                        [disabled]="sending() || !draft.trim()">
                  @if (sending()) {
                    <span class="spinner"></span>
                    <span>Sending...</span>
                  } @else {
                    <span>Send message</span>
                    <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                      <path d="M22 2L11 13" />
                      <path d="M22 2L15 22L11 13L2 9L22 2Z" />
                    </svg>
                  }
                </button>
              </div>
            </form>
          </section>

          <aside class="card inspector-panel" aria-label="Request and intervention details">
            <div class="inspector-head">
              <span class="eyebrow">Intervention details</span>
              <app-status-badge [value]="activeIntervention.status" />
            </div>

            @if (request(); as item) {
              @let meta = categoryMeta(item.category);
              <div class="req-brief">
                <app-category-icon [category]="item.category" [size]="42" />
                <div>
                  <span class="cat-pill" [style.background]="meta.tint" [style.color]="meta.color">{{ meta.label }}</span>
                  <h3>{{ item.title }}</h3>
                </div>
              </div>

              <p class="req-desc">{{ item.description }}</p>

              <dl class="meta-rows">
                <div>
                  <dt>Location</dt>
                  <dd>{{ item.location }}</dd>
                </div>
                <div>
                  <dt>Preferred date</dt>
                  <dd>{{ item.preferredDate | date: 'EEE d MMM y' }}</dd>
                </div>
                <div>
                  <dt>Assigned</dt>
                  <dd>{{ activeIntervention.createdAt | date: 'd MMM y, HH:mm' }}</dd>
                </div>
                @if (activeIntervention.startedAt) {
                  <div>
                    <dt>Started</dt>
                    <dd>{{ activeIntervention.startedAt | date: 'd MMM y, HH:mm' }}</dd>
                  </div>
                }
                @if (activeIntervention.completedAt) {
                  <div>
                    <dt>Completed</dt>
                    <dd>{{ activeIntervention.completedAt | date: 'd MMM y, HH:mm' }}</dd>
                  </div>
                }
              </dl>
            }

            @if (auth.isAuthenticated() && activeIntervention.requestId) {
              <div class="inspector-foot">
                <button type="button" class="btn btn-ghost is-danger btn-sm" (click)="reportOpen.set(true)">
                  Report request
                </button>
              </div>
            }
          </aside>
        </div>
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
    .eyebrow {
      display: inline-block;
      margin-bottom: 0.35rem;
      font-size: 0.74rem;
      font-weight: 700;
      text-transform: uppercase;
      letter-spacing: 0.08em;
      color: var(--teal);
    }
    .back {
      display: inline-flex;
      align-items: center;
      gap: 0.4rem;
      margin-bottom: 1.35rem;
      padding: 0.42rem 0.9rem 0.42rem 0.65rem;
      border-radius: 999px;
      border: 1px solid var(--line);
      background: var(--surface);
      color: var(--ink);
      font-size: 0.9rem;
      font-weight: 600;
      text-decoration: none;
      transition: border-color 0.2s var(--ease-editorial), background-color 0.2s var(--ease-editorial), color 0.2s var(--ease-editorial);
    }
    .back:hover {
      border-color: var(--peach);
      background: var(--surface-alt);
      color: var(--teal-dark);
    }
    .err-banner { margin-bottom: 1.25rem; }

    .chat-layout {
      display: grid;
      grid-template-columns: minmax(0, 1.65fr) minmax(280px, 0.95fr);
      gap: 1.5rem;
      align-items: start;
    }

    .chat-panel {
      overflow: hidden;
      border-radius: var(--radius-card);
      box-shadow: var(--shadow-sm);
      display: flex;
      flex-direction: column;
    }

    .chat-head {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      justify-content: space-between;
      gap: 0.75rem 1rem;
      padding: 1.15rem 1.4rem;
      border-bottom: 1px solid var(--line);
      background: var(--surface);
    }
    .participant {
      display: flex;
      align-items: center;
      gap: 0.85rem;
    }
    .avatar {
      flex: none;
      display: grid;
      place-items: center;
      width: 42px;
      height: 42px;
      border-radius: 50%;
      background: var(--teal-tint);
      color: var(--teal-dark);
      font: 800 1.05rem var(--font-display);
    }
    .chat-head h2 {
      margin: 0;
      font-size: 1.12rem;
      line-height: 1.2;
    }
    .chat-head p {
      margin: 0.15rem 0 0;
      font-size: 0.84rem;
    }
    .live-pill {
      display: inline-flex;
      align-items: center;
      gap: 0.45rem;
      padding: 0.28rem 0.75rem;
      border-radius: 999px;
      background: var(--ok-tint);
      color: var(--ok);
      font-size: 0.76rem;
      font-weight: 700;
    }
    .live-dot {
      width: 7px;
      height: 7px;
      border-radius: 50%;
      background: var(--ok);
    }

    .messages {
      min-height: 320px;
      max-height: 56vh;
      overflow-y: auto;
      padding: 1.35rem 1.4rem;
      display: flex;
      flex-direction: column;
      gap: 0.9rem;
      background: var(--bg);
    }
    .empty {
      margin: auto;
      text-align: center;
      padding: 1.5rem 1rem;
    }
    .empty p {
      margin: 0 0 0.25rem;
      font-weight: 700;
      color: var(--ink);
    }
    .empty span { font-size: 0.9rem; }

    .bubble {
      align-self: flex-start;
      max-width: min(82%, 560px);
      background: var(--surface);
      color: var(--ink);
      border: 1px solid var(--line);
      border-radius: 18px 18px 18px 6px;
      padding: 0.85rem 1.05rem;
      box-shadow: var(--shadow-sm);
    }
    .bubble.mine {
      align-self: flex-end;
      background: var(--teal);
      color: #fff;
      border-color: var(--teal-dark);
      border-radius: 18px 18px 6px 18px;
    }
    .bubble-top {
      display: flex;
      align-items: baseline;
      justify-content: space-between;
      gap: 1rem;
      margin-bottom: 0.3rem;
    }
    .bubble-top strong {
      font-size: 0.8rem;
      font-weight: 700;
      letter-spacing: 0.01em;
    }
    .bubble-top time {
      font-size: 0.74rem;
      color: var(--muted);
      white-space: nowrap;
    }
    .bubble.mine .bubble-top time {
      color: rgba(255, 255, 255, 0.84);
    }
    .bubble p {
      margin: 0;
      font-size: 0.96rem;
      line-height: 1.5;
      white-space: pre-wrap;
      overflow-wrap: anywhere;
    }

    .composer {
      border-top: 1px solid var(--line);
      padding: 1.1rem 1.35rem 1.2rem;
      background: var(--surface);
      display: grid;
      gap: 0.75rem;
    }
    .composer-input {
      min-height: 76px;
      resize: vertical;
    }
    .composer-bar {
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 1rem;
      flex-wrap: wrap;
    }

    .inspector-panel {
      position: sticky;
      top: 124px;
      padding: 1.45rem;
      border-radius: var(--radius-card);
      box-shadow: var(--shadow-sm);
      display: grid;
      gap: 1.1rem;
    }
    .inspector-head {
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 0.75rem;
      padding-bottom: 0.9rem;
      border-bottom: 1px solid var(--line);
    }
    .inspector-head .eyebrow { margin-bottom: 0; }
    .req-brief {
      display: flex;
      align-items: flex-start;
      gap: 0.85rem;
    }
    .req-brief h3 {
      margin: 0.35rem 0 0;
      font-size: 1.08rem;
      line-height: 1.25;
      overflow-wrap: anywhere;
    }
    .cat-pill {
      display: inline-flex;
      align-items: center;
      padding: 0.16rem 0.6rem;
      border-radius: 999px;
      font-size: 0.72rem;
      font-weight: 700;
    }
    .req-desc {
      margin: 0;
      font-size: 0.9rem;
      color: var(--muted);
      line-height: 1.55;
      display: -webkit-box;
      -webkit-line-clamp: 4;
      -webkit-box-orient: vertical;
      overflow: hidden;
    }
    .meta-rows {
      margin: 0;
      display: grid;
      gap: 0.75rem;
      padding: 0.95rem 1.05rem;
      border-radius: 16px;
      background: var(--bg);
      border: 1px solid var(--line);
    }
    .meta-rows > div {
      display: flex;
      justify-content: space-between;
      align-items: baseline;
      gap: 1rem;
      padding-bottom: 0.65rem;
      border-bottom: 1px solid var(--line);
    }
    .meta-rows > div:last-child {
      padding-bottom: 0;
      border-bottom: 0;
    }
    .meta-rows dt {
      font-size: 0.74rem;
      font-weight: 700;
      text-transform: uppercase;
      letter-spacing: 0.05em;
      color: var(--muted);
      flex: none;
    }
    .meta-rows dd {
      margin: 0;
      font-size: 0.88rem;
      font-weight: 600;
      color: var(--ink);
      text-align: right;
      overflow-wrap: anywhere;
    }
    .inspector-foot {
      padding-top: 0.75rem;
      border-top: 1px solid var(--line);
      display: flex;
      justify-content: flex-end;
    }

    .s1 { height: 28px; width: 45%; margin-bottom: 1rem; }
    .s2 { height: 180px; margin-bottom: 1rem; }
    .s3 { height: 42px; width: 30%; }

    @media (max-width: 900px) {
      .chat-layout {
        grid-template-columns: 1fr;
      }
      .inspector-panel {
        position: static;
      }
    }
  `]
})
export class ConversationComponent implements OnInit, OnDestroy {
  private readonly route = inject(ActivatedRoute);
  readonly auth = inject(AuthService);
  private readonly session = inject(SessionService);
  private readonly messaging = inject(MessagingApi);
  private readonly interventionApi = inject(InterventionApi);
  private readonly requestApi = inject(RequestApi);
  private readonly motion = inject(MotionService);
  private readonly host: ElementRef<HTMLElement> = inject(ElementRef);
  private readonly destroy$ = new Subject<void>();
  private motionSession: MotionSession | null = null;
  private animateTimer: ReturnType<typeof setTimeout> | null = null;

  readonly categoryMeta = categoryMeta;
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
      this.schedulePanelReveal();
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
    if (this.animateTimer !== null) {
      clearTimeout(this.animateTimer);
      this.animateTimer = null;
    }
    this.motionSession?.destroy();
    this.motionSession = null;
  }

  private schedulePanelReveal(): void {
    if (this.animateTimer !== null) {
      clearTimeout(this.animateTimer);
    }
    this.animateTimer = setTimeout(() => {
      this.animateTimer = null;
      this.motionSession?.destroy();
      const root = this.host.nativeElement;
      const panels = root.querySelectorAll('.chat-panel, .inspector-panel');
      if (!panels.length) return;
      this.motionSession = this.motion.createSession(
        root,
        ({ gsap, mm }) => {
          mm.add('(prefers-reduced-motion: no-preference)', () => {
            gsap.fromTo(
              panels,
              { y: 14, opacity: 0 },
              { y: 0, opacity: 1, duration: 0.42, stagger: 0.08, ease: 'power3.out', clearProps: 'transform,opacity' }
            );
          });
        },
        { smoothScroll: false }
      );
    }, 0);
  }

  private loadMessages(): void {
    if (!this.participantKey) return;
    this.messaging.getMessages(this.interventionId, this.participantKey).subscribe({
      next: messages => this.messages.set(messages),
      error: err => this.error.set(describeError(err, 'offer'))
    });
  }
}
