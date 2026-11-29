import { DatePipe } from '@angular/common';
import { AfterViewInit, Component, ElementRef, OnDestroy, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { describeError } from '../../core/api-error';
import { AdminService } from '../../core/admin.service';
import { AuthService } from '../../core/auth.service';
import {
  AccountStatus,
  AssociationDto,
  MODERATION_ACTION_LABEL,
  ModerationAction,
  ModerationReportDto,
  REPORT_REASON_LABEL,
  ReportStatus,
  UserProfile,
  UserRole,
  VerificationStatus
} from '../../core/models';
import { MotionService, MotionSession } from '../../core/motion.service';
import { ToastService } from '../../core/toast.service';
import { ConfirmDialogComponent } from '../../shared/confirm-dialog.component';
import { EmptyStateComponent } from '../../shared/empty-state.component';
import { StatusBadgeComponent } from '../../shared/status-badge.component';

type AdminTab = 'users' | 'associations' | 'reports';

const ASSIGNABLE_ROLES: UserRole[] = ['BENEFICIARY', 'VOLUNTEER', 'COORDINATOR', 'ADMIN'];

@Component({
  selector: 'app-admin-dashboard',
  standalone: true,
  imports: [DatePipe, FormsModule, StatusBadgeComponent, EmptyStateComponent, ConfirmDialogComponent],
  template: `
    <div class="container page">
      <div class="page-head">
        <div>
          <span class="eyebrow">Platform governance</span>
          <h1>Admin control center</h1>
          <p class="muted">Manage community accounts, verify coordinator associations, and resolve moderation reports.</p>
        </div>
        <button type="button" class="btn btn-outline btn-sm" (click)="refreshAll()">Refresh all</button>
      </div>

      <section class="summary-grid" aria-label="Platform overview">
        <article class="bento-metric is-ink">
          <div class="metric-top">
            <span>Loaded users</span>
            <span class="icon-disc is-peach" aria-hidden="true">
              <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="#13242e" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
                <path d="M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2" /><circle cx="9" cy="7" r="4" />
                <path d="M22 21v-2a4 4 0 0 0-3-3.87" /><path d="M16 3.13a4 4 0 0 1 0 7.75" />
              </svg>
            </span>
          </div>
          <strong>{{ totalUsersCount() }}</strong>
          <span class="metric-pill">Directory active</span>
        </article>

        <article class="card bento-metric">
          <div class="metric-top">
            <span>Pending associations</span>
            <span class="icon-disc is-teal" aria-hidden="true">
              <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="#13242e" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
                <path d="M3 21h18" /><path d="M5 21V7l8-4v18" /><path d="M19 21V11l-6-4" />
              </svg>
            </span>
          </div>
          <strong>{{ pendingAssociationsCount() }}</strong>
          <span class="metric-sub">{{ pendingAssociationsCount() === 0 ? 'All reviewed' : 'Awaiting verification' }}</span>
        </article>

        <article class="card bento-metric">
          <div class="metric-top">
            <span>Open moderation reports</span>
            <span class="icon-disc is-red" aria-hidden="true">
              <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="#13242e" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
                <path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10Z" /><path d="M12 8v4" /><path d="M12 16h.01" />
              </svg>
            </span>
          </div>
          <strong>{{ openReportsCount() }}</strong>
          <span class="metric-sub">{{ openReportsCount() === 0 ? 'Queue clear' : 'Needs attention' }}</span>
        </article>
      </section>

      <div class="tab-bar" role="tablist" aria-label="Admin sections">
        <button type="button" role="tab" class="tab-btn"
                [class.active]="activeTab() === 'users'"
                [attr.aria-selected]="activeTab() === 'users'"
                (click)="selectTab('users')">
          Users
        </button>
        <button type="button" role="tab" class="tab-btn"
                [class.active]="activeTab() === 'associations'"
                [attr.aria-selected]="activeTab() === 'associations'"
                (click)="selectTab('associations')">
          Associations
          @if (pendingAssociationsCount() > 0) {
            <span class="tab-count">{{ pendingAssociationsCount() }}</span>
          }
        </button>
        <button type="button" role="tab" class="tab-btn"
                [class.active]="activeTab() === 'reports'"
                [attr.aria-selected]="activeTab() === 'reports'"
                (click)="selectTab('reports')">
          Moderation queue
          @if (openReportsCount() > 0) {
            <span class="tab-count">{{ openReportsCount() }}</span>
          }
        </button>
      </div>

      @if (activeTab() === 'users') {
        <section class="card card-pad rq-fade-in" aria-label="User management">
          <form class="filter-bar" (ngSubmit)="loadUsers()">
            <div class="filter-field grow">
              <label class="sr-only" for="admin-user-search">Search users</label>
              <input id="admin-user-search" type="search" class="input"
                     [(ngModel)]="userSearch" name="userSearch"
                     placeholder="Search by name or email...">
            </div>

            <div class="filter-field">
              <label class="sr-only" for="admin-user-role">Filter by role</label>
              <select id="admin-user-role" class="input" [(ngModel)]="userRoleFilter"
                      name="userRoleFilter" (ngModelChange)="loadUsers()">
                <option value="">All roles</option>
                <option value="BENEFICIARY">Beneficiary</option>
                <option value="VOLUNTEER">Volunteer</option>
                <option value="COORDINATOR">Coordinator</option>
                <option value="ADMIN">Admin</option>
              </select>
            </div>

            <div class="filter-field">
              <label class="sr-only" for="admin-user-status">Filter by status</label>
              <select id="admin-user-status" class="input" [(ngModel)]="userStatusFilter"
                      name="userStatusFilter" (ngModelChange)="loadUsers()">
                <option value="">All statuses</option>
                <option value="ACTIVE">Active</option>
                <option value="SUSPENDED">Suspended</option>
                <option value="DELETED">Deleted</option>
              </select>
            </div>

            <button type="submit" class="btn btn-primary btn-sm">Search</button>
          </form>

          @if (usersError()) {
            <div class="notice notice-error err-banner" role="alert">
              <p>{{ usersError() }}</p>
              <button type="button" class="btn btn-outline btn-sm" (click)="loadUsers()">Retry</button>
            </div>
          } @else if (usersLoading()) {
            <p class="muted">Loading users...</p>
          } @else if (users().length === 0) {
            <app-empty-state title="No matching users" text="Try adjusting your search or filter criteria." />
          } @else {
            <div class="table-wrap">
              <table class="data-table">
                <thead>
                  <tr>
                    <th>User</th>
                    <th>Details</th>
                    <th>Status</th>
                    <th>Assign role</th>
                    <th>Actions</th>
                  </tr>
                </thead>
                <tbody>
                  @for (u of users(); track u.id) {
                    <tr class="rq-item-in">
                      <td>
                        <div class="user-row-cell">
                          <span class="user-disc" aria-hidden="true">{{ (u.fullName.trim()[0] || '?').toUpperCase() }}</span>
                          <div class="user-cell">
                            <strong>
                              {{ u.fullName }}
                              @if (isSelf(u)) {
                                <span class="self-tag">(You)</span>
                              }
                            </strong>
                            <span class="muted">{{ u.email }}</span>
                          </div>
                        </div>
                      </td>
                      <td>
                        <div class="meta-cell">
                          @if (u.location) { <span>{{ u.location }}</span> }
                          @if (u.associationName) { <span class="assoc-tag">Assoc: {{ u.associationName }}</span> }
                          @if (!u.location && !u.associationName) { <span class="muted">—</span> }
                        </div>
                      </td>
                      <td>
                        <app-status-badge [value]="u.accountStatus" />
                      </td>
                      <td>
                        <label class="sr-only" [for]="'role-' + u.id">Assign role for {{ u.fullName }}</label>
                        <select [id]="'role-' + u.id" class="input role-select"
                                [ngModel]="u.role"
                                (ngModelChange)="changeRole(u, $event)"
                                [disabled]="isSelf(u) || u.accountStatus === 'DELETED' || busyUserId() === u.id">
                          @for (r of roles; track r) {
                            <option [value]="r">{{ r }}</option>
                          }
                        </select>
                      </td>
                      <td>
                        <div class="row action-row">
                          @if (u.accountStatus === 'ACTIVE') {
                            <button type="button" class="btn btn-outline btn-sm"
                                    [disabled]="isSelf(u) || busyUserId() === u.id"
                                    (click)="toggleStatus(u, 'SUSPENDED')">
                              Suspend
                            </button>
                          } @else if (u.accountStatus === 'SUSPENDED') {
                            <button type="button" class="btn btn-primary btn-sm"
                                    [disabled]="isSelf(u) || busyUserId() === u.id"
                                    (click)="toggleStatus(u, 'ACTIVE')">
                              Reactivate
                            </button>
                          }

                          <button type="button" class="btn btn-ghost is-danger btn-sm"
                                  [disabled]="isSelf(u) || u.accountStatus === 'DELETED' || busyUserId() === u.id"
                                  (click)="userToDelete.set(u)">
                            Delete
                          </button>
                        </div>
                      </td>
                    </tr>
                  }
                </tbody>
              </table>
            </div>
          }
        </section>
      }

      @if (activeTab() === 'associations') {
        <section class="stack rq-fade-in" aria-label="Association verification">
          <div class="chip-bar">
            @for (opt of assocFilters; track opt.value) {
              <button type="button" class="chip-btn"
                      [class.active]="assocStatusFilter() === opt.value"
                      (click)="setAssocFilter(opt.value)">
                {{ opt.label }}
              </button>
            }
          </div>

          @if (assocError()) {
            <div class="notice notice-error err-banner" role="alert">
              <p>{{ assocError() }}</p>
              <button type="button" class="btn btn-outline btn-sm" (click)="loadAssociations()">Retry</button>
            </div>
          } @else if (assocLoading()) {
            <div class="card card-pad"><p class="muted">Loading associations...</p></div>
          } @else if (associations().length === 0) {
            <app-empty-state title="No associations found" text="No coordinator associations match this filter." />
          } @else {
            <div class="card-list">
              @for (assoc of associations(); track assoc.id) {
                <article class="card card-pad admin-item rq-item-in">
                  <div class="item-head">
                    <div>
                      <h2>{{ assoc.name }}</h2>
                      <p class="muted">
                        @if (assoc.registrationNumber) {
                          Reg #{{ assoc.registrationNumber }} ·
                        }
                        @if (assoc.coordinatorName || assoc.coordinatorEmail) {
                          Coordinator: <strong>{{ assoc.coordinatorName || 'Coordinator' }}</strong>
                          @if (assoc.coordinatorEmail) { ({{ assoc.coordinatorEmail }}) }
                        }
                      </p>
                    </div>
                    <app-status-badge [value]="assoc.verificationStatus" />
                  </div>

                  @if (assoc.description) {
                    <p class="item-desc">{{ assoc.description }}</p>
                  }

                  @if (assoc.verificationNote) {
                    <p class="note-preview">
                      <strong>Last note:</strong> {{ assoc.verificationNote }}
                      @if (assoc.verifiedAt) {
                        <span class="muted"> · {{ assoc.verifiedAt | date: 'd MMM y, HH:mm' }}</span>
                      }
                    </p>
                  }

                  <div class="verify-controls">
                    <div class="field note-field">
                      <label [for]="'assoc-note-' + assoc.id">Verification note (optional)</label>
                      <input [id]="'assoc-note-' + assoc.id" type="text" class="input"
                             [(ngModel)]="assocNotes[assoc.id]"
                             placeholder="Reason or verification remark...">
                    </div>
                    <div class="row">
                      <button type="button" class="btn btn-primary btn-sm"
                              [disabled]="busyAssocId() === assoc.id || assoc.verificationStatus === 'APPROVED'"
                              (click)="verifyAssociation(assoc, 'APPROVED')">
                        Approve
                      </button>
                      <button type="button" class="btn btn-danger btn-sm"
                              [disabled]="busyAssocId() === assoc.id || assoc.verificationStatus === 'REJECTED'"
                              (click)="verifyAssociation(assoc, 'REJECTED')">
                        Reject
                      </button>
                    </div>
                  </div>
                </article>
              }
            </div>
          }
        </section>
      }

      @if (activeTab() === 'reports') {
        <section class="stack rq-fade-in" aria-label="Moderation reports queue">
          <div class="chip-bar">
            @for (opt of reportFilters; track opt.value) {
              <button type="button" class="chip-btn"
                      [class.active]="reportStatusFilter() === opt.value"
                      (click)="setReportFilter(opt.value)">
                {{ opt.label }}
              </button>
            }
          </div>

          @if (reportsError()) {
            <div class="notice notice-error err-banner" role="alert">
              <p>{{ reportsError() }}</p>
              <button type="button" class="btn btn-outline btn-sm" (click)="loadReports()">Retry</button>
            </div>
          } @else if (reportsLoading()) {
            <div class="card card-pad"><p class="muted">Loading moderation queue...</p></div>
          } @else if (reports().length === 0) {
            <app-empty-state title="Moderation queue is clear" text="No reports match the selected status." />
          } @else {
            <div class="card-list">
              @for (rep of reports(); track rep.id) {
                <article class="card card-pad admin-item rq-item-in">
                  <div class="item-head">
                    <div>
                      <div class="row">
                        <span class="reason-tag">{{ reasonLabel(rep.reason) }}</span>
                        <span class="target-tag">{{ rep.targetType }}</span>
                      </div>
                      <p class="muted target-line">
                        Target ID: <code>{{ rep.targetId }}</code> · Reported by <strong>{{ rep.reporterName }}</strong>
                        · {{ rep.createdAt | date: 'd MMM y, HH:mm' }}
                      </p>
                    </div>
                    <app-status-badge [value]="rep.status" />
                  </div>

                  <p class="report-body">{{ rep.details }}</p>

                  @if (rep.status === 'OPEN' || rep.status === 'UNDER_REVIEW') {
                    <div class="resolve-box">
                      <div class="field note-field">
                        <label [for]="'rep-note-' + rep.id">Admin note (optional)</label>
                        <input [id]="'rep-note-' + rep.id" type="text" class="input"
                               [(ngModel)]="reportNotes[rep.id]"
                               placeholder="Document moderation decision...">
                      </div>
                      <div class="row">
                        @if (rep.targetType === 'REQUEST') {
                          <button type="button" class="btn btn-danger btn-sm"
                                  [disabled]="busyReportId() === rep.id"
                                  (click)="resolveReport(rep, 'ACTION_TAKEN', 'REQUEST_REMOVED')">
                            Remove Request
                          </button>
                        }
                        <button type="button" class="btn btn-outline btn-sm"
                                [disabled]="busyReportId() === rep.id"
                                (click)="resolveReport(rep, 'ACTION_TAKEN', 'USER_SUSPENDED')">
                          Suspend Reported User
                        </button>
                        <button type="button" class="btn btn-outline btn-sm"
                                [disabled]="busyReportId() === rep.id"
                                (click)="resolveReport(rep, 'ACTION_TAKEN', 'WARNING_ISSUED')">
                          Issue Warning
                        </button>
                        <button type="button" class="btn btn-ghost btn-sm"
                                [disabled]="busyReportId() === rep.id"
                                (click)="resolveReport(rep, 'DISMISSED', 'NONE')">
                          Dismiss
                        </button>
                      </div>
                    </div>
                  } @else {
                    <div class="note-preview">
                      <strong>Resolution:</strong> {{ actionLabel(rep.actionTaken) }}
                      @if (rep.adminNote) { — {{ rep.adminNote }} }
                      @if (rep.resolvedAt) {
                        <span class="muted"> · {{ rep.resolvedAt | date: 'd MMM y, HH:mm' }}</span>
                      }
                    </div>
                  }
                </article>
              }
            </div>
          }
        </section>
      }
    </div>

    <app-confirm-dialog
      [open]="!!userToDelete()"
      title="Delete user account?"
      [text]="'Delete ' + (userToDelete()?.fullName ?? 'this user') + ' (' + (userToDelete()?.email ?? '') + ')? This marks the account as deleted.'"
      confirmLabel="Delete user"
      cancelLabel="Cancel"
      [danger]="true"
      [busy]="!!busyUserId()"
      (confirmed)="confirmDeleteUser()"
      (cancelled)="userToDelete.set(null)" />
  `,
  styles: [`
    .eyebrow {
      display: inline-block;
      font-size: 0.78rem;
      font-weight: 700;
      text-transform: uppercase;
      letter-spacing: 0.08em;
      color: var(--teal);
      margin-bottom: 0.35rem;
    }
    .err-banner { justify-content: space-between; align-items: center; }
    .summary-grid {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(215px, 1fr));
      gap: 1.1rem;
      margin-bottom: 1.65rem;
    }
    .bento-metric {
      padding: 1.3rem 1.45rem;
      border-radius: var(--radius-card);
      display: grid;
      gap: 0.55rem;
    }
    .bento-metric.is-ink {
      background: var(--ink);
      color: #fff;
      border: 1px solid var(--ink);
      box-shadow: var(--shadow-md);
    }
    .bento-metric.is-ink .metric-top span:first-child { color: rgba(255, 255, 255, 0.78); }
    .bento-metric.is-ink strong { color: #fff; }
    .metric-top { display: flex; align-items: center; justify-content: space-between; gap: 0.5rem; }
    .metric-top span:first-child { color: var(--muted); font-size: 0.9rem; font-weight: 600; }
    .bento-metric strong {
      font-family: var(--font-display);
      font-size: clamp(1.9rem, 3vw, 2.35rem);
      font-weight: 800;
      line-height: 1.05;
      color: var(--ink);
    }
    .metric-pill {
      display: inline-flex;
      width: fit-content;
      padding: 0.2rem 0.65rem;
      border-radius: 999px;
      background: rgba(234, 191, 169, 0.22);
      color: var(--peach-light);
      font-size: 0.78rem;
      font-weight: 700;
    }
    .metric-sub { font-size: 0.82rem; color: var(--muted); font-weight: 500; }
    .icon-disc {
      width: 38px;
      height: 38px;
      border-radius: 50%;
      display: inline-flex;
      align-items: center;
      justify-content: center;
      flex: none;
    }
    .icon-disc.is-peach { background: var(--peach-light); }
    .icon-disc.is-teal { background: var(--teal-tint); }
    .icon-disc.is-red { background: var(--red-tint); }
    .tab-bar {
      display: inline-flex;
      flex-wrap: wrap;
      gap: 0.35rem;
      margin-bottom: 1.35rem;
      padding: 0.35rem;
      border-radius: 999px;
      background: var(--surface-alt);
      border: 1px solid var(--line);
    }
    .tab-btn {
      display: inline-flex;
      align-items: center;
      gap: 0.5rem;
      padding: 0.55rem 1.15rem;
      border: none;
      border-radius: 999px;
      background: transparent;
      color: var(--muted);
      font: 600 0.94rem var(--font-body);
      cursor: pointer;
      transition: background-color 0.22s var(--ease-editorial), color 0.22s var(--ease-editorial), transform 0.18s var(--ease-editorial);
    }
    .tab-btn:hover { color: var(--ink); }
    .tab-btn:active { transform: scale(0.97); }
    .tab-btn.active { background: var(--ink); color: #fff; }
    .tab-count {
      padding: 0.1rem 0.5rem;
      border-radius: 999px;
      background: var(--peach);
      color: var(--ink);
      font-size: 0.76rem;
      font-weight: 800;
    }
    .filter-bar { display: flex; flex-wrap: wrap; gap: 0.75rem; align-items: center; margin-bottom: 1.25rem; }
    .filter-field { min-width: 165px; }
    .filter-field.grow { flex: 1 1 240px; }
    .table-wrap { overflow-x: auto; border-radius: 16px; border: 1px solid var(--line); }
    .data-table { width: 100%; border-collapse: collapse; min-width: 720px; background: var(--surface); }
    .data-table thead th {
      padding: 0.85rem 1rem;
      background: var(--surface-alt);
      border-bottom: 1px solid var(--line);
      text-align: left;
      font-size: 0.78rem;
      font-weight: 700;
      text-transform: uppercase;
      letter-spacing: 0.06em;
      color: var(--muted);
    }
    .data-table tbody td {
      padding: 0.9rem 1rem;
      border-bottom: 1px solid var(--line);
      text-align: left;
      vertical-align: middle;
    }
    .data-table tbody tr:last-child td { border-bottom: none; }
    .data-table tbody tr { transition: background-color 0.16s var(--ease-editorial); }
    .data-table tbody tr:hover { background: var(--bg); }
    .user-row-cell { display: flex; align-items: center; gap: 0.75rem; }
    .user-disc {
      width: 36px;
      height: 36px;
      border-radius: 50%;
      background: var(--teal-tint);
      color: var(--teal-dark);
      display: inline-flex;
      align-items: center;
      justify-content: center;
      font: 700 0.95rem var(--font-display);
      flex: none;
    }
    .user-cell, .meta-cell { display: grid; gap: 0.15rem; font-size: 0.92rem; }
    .assoc-tag { font-size: 0.84rem; color: var(--teal-dark); font-weight: 600; }
    .self-tag { color: var(--teal); font-size: 0.82rem; font-weight: 700; }
    .role-select { min-height: 40px; padding: 0.4rem 0.75rem; min-width: 145px; border-radius: 999px; }
    .action-row { flex-wrap: nowrap; }
    .chip-bar { display: flex; flex-wrap: wrap; gap: 0.45rem; }
    .chip-btn {
      padding: 0.45rem 1rem;
      border: 1.5px solid var(--line);
      border-radius: 999px;
      background: var(--surface);
      color: var(--ink);
      font: 600 0.88rem var(--font-body);
      cursor: pointer;
      transition: background-color 0.2s var(--ease-editorial), border-color 0.2s var(--ease-editorial);
    }
    .chip-btn:hover { border-color: var(--teal); background: var(--teal-tint); color: var(--teal-dark); }
    .chip-btn.active { background: var(--teal); border-color: var(--teal); color: #fff; }
    .card-list { display: grid; gap: 1.1rem; }
    .admin-item { display: grid; gap: 0.95rem; }
    .admin-item:hover { box-shadow: var(--shadow-md); }
    .item-head { display: flex; justify-content: space-between; align-items: flex-start; gap: 1rem; flex-wrap: wrap; }
    .item-head h2 { margin-bottom: 0.25rem; font-size: 1.3rem; }
    .item-head p { margin: 0; }
    .item-desc { margin: 0; }
    .verify-controls, .resolve-box {
      display: grid;
      gap: 0.85rem;
      padding: 1rem 1.15rem;
      border-radius: 16px;
      background: var(--bg);
      border: 1px solid var(--line);
    }
    .note-field { margin-bottom: 0; }
    .note-preview {
      margin: 0;
      padding: 0.7rem 0.95rem;
      border-radius: 14px;
      background: var(--bg);
      border: 1px solid var(--line);
      font-size: 0.92rem;
    }
    .reason-tag { font-family: var(--font-display); font-weight: 700; font-size: 1.05rem; color: var(--ink); }
    .target-tag {
      padding: 0.18rem 0.65rem;
      border-radius: 999px;
      background: var(--teal-tint);
      color: var(--teal-dark);
      font-size: 0.78rem;
      font-weight: 700;
    }
    .target-line { margin-top: 0.35rem !important; font-size: 0.88rem; }
    .target-line code { font-size: 0.82rem; word-break: break-all; background: var(--surface-alt); padding: 0.1rem 0.35rem; border-radius: 6px; }
    .report-body { margin: 0; white-space: pre-line; }
    @media (max-width: 600px) {
      .tab-bar { border-radius: 20px; width: 100%; }
    }
  `]
})
export class AdminDashboardComponent implements OnInit, AfterViewInit, OnDestroy {
  private readonly adminService = inject(AdminService);
  private readonly auth = inject(AuthService);
  private readonly toast = inject(ToastService);
  private readonly motion = inject(MotionService);
  private readonly host: ElementRef<HTMLElement> = inject(ElementRef);
  private motionSession: MotionSession | null = null;

  readonly roles = ASSIGNABLE_ROLES;
  readonly activeTab = signal<AdminTab>('users');

  // Users state
  readonly users = signal<UserProfile[]>([]);
  readonly usersLoading = signal(false);
  readonly usersError = signal<string | null>(null);
  readonly busyUserId = signal<string | null>(null);
  readonly userToDelete = signal<UserProfile | null>(null);
  userSearch = '';
  userRoleFilter: UserRole | '' = '';
  userStatusFilter: AccountStatus | '' = '';

  // Associations state
  readonly associations = signal<AssociationDto[]>([]);
  readonly assocLoading = signal(false);
  readonly assocError = signal<string | null>(null);
  readonly assocStatusFilter = signal<VerificationStatus | 'ALL'>('ALL');
  readonly busyAssocId = signal<string | null>(null);
  readonly assocNotes: Record<string, string> = {};
  readonly assocFilters: { value: VerificationStatus | 'ALL'; label: string }[] = [
    { value: 'ALL', label: 'All' },
    { value: 'PENDING', label: 'Pending' },
    { value: 'APPROVED', label: 'Approved' },
    { value: 'REJECTED', label: 'Rejected' }
  ];

  // Reports state
  readonly reports = signal<ModerationReportDto[]>([]);
  readonly reportsLoading = signal(false);
  readonly reportsError = signal<string | null>(null);
  readonly reportStatusFilter = signal<ReportStatus | 'ALL'>('ALL');
  readonly busyReportId = signal<string | null>(null);
  readonly reportNotes: Record<string, string> = {};
  readonly reportFilters: { value: ReportStatus | 'ALL'; label: string }[] = [
    { value: 'ALL', label: 'All' },
    { value: 'OPEN', label: 'Open' },
    { value: 'ACTION_TAKEN', label: 'Action taken' },
    { value: 'DISMISSED', label: 'Dismissed' }
  ];

  readonly totalUsersCount = signal(0);
  readonly pendingAssociationsCount = signal(0);
  readonly openReportsCount = signal(0);

  ngOnInit(): void {
    this.refreshAll();
  }

  ngAfterViewInit(): void {
    this.motionSession = this.motion.createSession(
      this.host.nativeElement,
      ({ gsap, mm }) => {
        mm.add('(prefers-reduced-motion: no-preference)', () => {
          const tl = gsap.timeline({ defaults: { ease: 'power3.out' } });
          tl.from('.page-head', { y: 14, opacity: 0, duration: 0.36, clearProps: 'transform,opacity' })
            .from('.bento-metric', { y: 16, opacity: 0, duration: 0.4, stagger: 0.06, clearProps: 'transform,opacity' }, '-=0.22')
            .from('.tab-bar', { y: 10, opacity: 0, duration: 0.32, clearProps: 'transform,opacity' }, '-=0.2');
        });
      },
      { smoothScroll: false }
    );
  }

  ngOnDestroy(): void {
    this.motionSession?.destroy();
    this.motionSession = null;
  }

  refreshAll(): void {
    this.loadUsers();
    this.loadAssociations();
    this.loadReports();
    this.loadGlobalSummaryCounts();
  }

  private loadGlobalSummaryCounts(): void {
    this.adminService.getUsers({}).subscribe({
      next: list => this.totalUsersCount.set(list.length),
      error: () => {}
    });
    this.adminService.getAssociations('PENDING').subscribe({
      next: list => this.pendingAssociationsCount.set(list.length),
      error: () => {}
    });
    this.adminService.getReports('ALL').subscribe({
      next: list => this.openReportsCount.set(
        list.filter(r => r.status === 'OPEN' || r.status === 'UNDER_REVIEW').length
      ),
      error: () => {}
    });
  }

  selectTab(tab: AdminTab): void {
    this.activeTab.set(tab);
  }

  isSelf(user: UserProfile): boolean {
    return this.auth.user()?.id === user.id;
  }

  loadUsers(): void {
    this.usersLoading.set(true);
    this.usersError.set(null);
    this.adminService.getUsers({
      role: this.userRoleFilter,
      status: this.userStatusFilter,
      search: this.userSearch
    }).subscribe({
      next: list => {
        this.users.set(list);
        if (!this.userRoleFilter && !this.userStatusFilter && !this.userSearch.trim()) {
          this.totalUsersCount.set(list.length);
        }
        this.usersLoading.set(false);
      },
      error: err => {
        this.usersError.set(describeError(err, 'auth'));
        this.usersLoading.set(false);
      }
    });
  }

  changeRole(user: UserProfile, newRole: UserRole): void {
    if (this.isSelf(user) || user.role === newRole || this.busyUserId()) return;
    this.busyUserId.set(user.id);
    this.adminService.updateUserRole(user.id, newRole).subscribe({
      next: updated => {
        this.users.update(list => list.map(item => item.id === updated.id ? updated : item));
        this.busyUserId.set(null);
        this.toast.success(`Updated ${updated.fullName}'s role to ${updated.role}.`);
      },
      error: err => {
        this.busyUserId.set(null);
        this.toast.error(describeError(err, 'auth'));
        this.loadUsers();
      }
    });
  }

  toggleStatus(user: UserProfile, status: AccountStatus): void {
    if (this.isSelf(user) || this.busyUserId()) return;
    this.busyUserId.set(user.id);
    this.adminService.updateUserStatus(user.id, status).subscribe({
      next: updated => {
        this.users.update(list => list.map(item => item.id === updated.id ? updated : item));
        this.busyUserId.set(null);
        this.toast.success(
          status === 'SUSPENDED'
            ? `${updated.fullName} has been suspended.`
            : `${updated.fullName} has been reactivated.`
        );
      },
      error: err => {
        this.busyUserId.set(null);
        this.toast.error(describeError(err, 'auth'));
      }
    });
  }

  confirmDeleteUser(): void {
    const user = this.userToDelete();
    if (!user || this.isSelf(user) || this.busyUserId()) return;
    this.busyUserId.set(user.id);
    this.adminService.deleteUser(user.id).subscribe({
      next: () => {
        this.busyUserId.set(null);
        this.userToDelete.set(null);
        this.toast.success(`${user.fullName} marked as deleted.`);
        this.loadUsers();
        this.loadGlobalSummaryCounts();
      },
      error: err => {
        this.busyUserId.set(null);
        this.userToDelete.set(null);
        this.toast.error(describeError(err, 'auth'));
      }
    });
  }

  setAssocFilter(status: VerificationStatus | 'ALL'): void {
    this.assocStatusFilter.set(status);
    this.loadAssociations();
  }

  loadAssociations(): void {
    this.assocLoading.set(true);
    this.assocError.set(null);
    this.adminService.getAssociations(this.assocStatusFilter()).subscribe({
      next: list => {
        const sorted = [...list].sort((a, b) => {
          const rank = (s: VerificationStatus) => s === 'PENDING' ? 0 : s === 'REJECTED' ? 1 : 2;
          return rank(a.verificationStatus) - rank(b.verificationStatus);
        });
        this.associations.set(sorted);
        this.assocLoading.set(false);
      },
      error: err => {
        this.assocError.set(describeError(err, 'auth'));
        this.assocLoading.set(false);
      }
    });
  }

  verifyAssociation(assoc: AssociationDto, decision: 'APPROVED' | 'REJECTED'): void {
    if (this.busyAssocId()) return;
    const note = this.assocNotes[assoc.id]?.trim();
    this.busyAssocId.set(assoc.id);
    this.adminService.verifyAssociation(assoc.id, {
      decision,
      note: note || undefined
    }).subscribe({
      next: updated => {
        this.busyAssocId.set(null);
        this.assocNotes[assoc.id] = '';
        this.toast.success(`${updated.name} ${decision === 'APPROVED' ? 'approved' : 'rejected'}.`);
        this.loadAssociations();
        this.loadGlobalSummaryCounts();
      },
      error: err => {
        this.busyAssocId.set(null);
        this.toast.error(describeError(err, 'auth'));
      }
    });
  }

  setReportFilter(status: ReportStatus | 'ALL'): void {
    this.reportStatusFilter.set(status);
    this.loadReports();
  }

  loadReports(): void {
    this.reportsLoading.set(true);
    this.reportsError.set(null);
    this.adminService.getReports(this.reportStatusFilter()).subscribe({
      next: list => {
        const sorted = [...list].sort((a, b) => {
          const rank = (s: ReportStatus) => s === 'OPEN' ? 0 : s === 'UNDER_REVIEW' ? 1 : 2;
          return rank(a.status) - rank(b.status);
        });
        this.reports.set(sorted);
        this.reportsLoading.set(false);
      },
      error: err => {
        this.reportsError.set(describeError(err, 'auth'));
        this.reportsLoading.set(false);
      }
    });
  }

  resolveReport(
    report: ModerationReportDto,
    resolution: 'ACTION_TAKEN' | 'DISMISSED',
    action: ModerationAction
  ): void {
    if (this.busyReportId()) return;
    const adminNote = this.reportNotes[report.id]?.trim();
    this.busyReportId.set(report.id);
    this.adminService.resolveReport(report.id, {
      resolution,
      action,
      adminNote: adminNote || undefined
    }).subscribe({
      next: () => {
        this.busyReportId.set(null);
        this.reportNotes[report.id] = '';
        this.toast.success(
          resolution === 'DISMISSED'
            ? 'Report dismissed.'
            : `Moderation action applied (${this.actionLabel(action)}).`
        );
        this.loadReports();
        this.loadGlobalSummaryCounts();
        if (action === 'USER_SUSPENDED') {
          this.loadUsers();
        }
      },
      error: err => {
        this.busyReportId.set(null);
        this.toast.error(describeError(err, 'auth'));
      }
    });
  }

  reasonLabel(reason: ModerationReportDto['reason']): string {
    return REPORT_REASON_LABEL[reason] ?? reason;
  }

  actionLabel(action: ModerationAction): string {
    return MODERATION_ACTION_LABEL[action] ?? action;
  }
}
