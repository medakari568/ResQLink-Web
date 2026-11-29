import { DatePipe } from '@angular/common';
import { Component, Input } from '@angular/core';
import { AssistanceRequest, categoryMeta } from '../core/models';
import { CategoryIconComponent } from './category-icon.component';
import { StatusBadgeComponent } from './status-badge.component';

@Component({
  selector: 'app-request-summary',
  standalone: true,
  imports: [DatePipe, CategoryIconComponent, StatusBadgeComponent],
  template: `
    <section class="card pad">
      <div class="head">
        <app-category-icon [category]="request.category" [size]="56" />
        <div class="t">
          <span class="cat" [style.background]="meta.tint" [style.color]="meta.color">{{ meta.label }}</span>
          <h1>{{ request.title }}</h1>
        </div>
        <app-status-badge class="status" [value]="request.status" />
      </div>
      <p class="desc">{{ request.description }}</p>
      <dl class="facts">
        <div><dt>Location</dt><dd>{{ request.location }}</dd></div>
        <div><dt>Preferred date</dt><dd>{{ request.preferredDate | date: 'fullDate' }}</dd></div>
        <div><dt>Posted</dt><dd>{{ request.createdAt | date: 'medium' }}</dd></div>
      </dl>
    </section>`,
  styles: [`
    .pad {
      padding: clamp(1.45rem, 3.2vw, 2.2rem);
      border-radius: var(--radius-card);
    }
    .head {
      display: flex;
      gap: 1.1rem;
      align-items: flex-start;
      flex-wrap: wrap;
      padding-bottom: 1.35rem;
      border-bottom: 1px solid var(--line);
    }
    .t {
      flex: 1;
      min-width: 210px;
      display: grid;
      gap: 0.45rem;
      justify-items: start;
    }
    .status {
      flex: none;
      align-self: flex-start;
      margin-top: 0.15rem;
    }
    .cat {
      display: inline-flex;
      align-items: center;
      padding: 0.22rem 0.72rem;
      border-radius: 999px;
      font-size: 0.78rem;
      font-weight: 700;
      letter-spacing: 0.02em;
      line-height: 1.3;
    }
    h1 {
      font-size: clamp(1.6rem, 3.5vw, 2.2rem);
      line-height: 1.15;
      margin: 0;
      overflow-wrap: anywhere;
    }
    .desc {
      margin: 1.35rem 0 1.5rem;
      font-size: 1.04rem;
      line-height: 1.65;
      color: var(--ink);
      white-space: pre-line;
      overflow-wrap: anywhere;
      max-width: 70ch;
    }
    .facts {
      margin: 0;
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(180px, 1fr));
      gap: 1rem 1.25rem;
      padding: 1rem 1.2rem;
      border-radius: 16px;
      background: var(--bg);
      border: 1px solid var(--line);
    }
    dt {
      font-size: 0.74rem;
      font-weight: 700;
      text-transform: uppercase;
      letter-spacing: 0.05em;
      color: var(--muted);
      margin-bottom: 0.2rem;
    }
    dd {
      margin: 0;
      font-weight: 600;
      color: var(--ink);
      overflow-wrap: anywhere;
    }
  `]
})
export class RequestSummaryComponent {
  @Input({ required: true }) request!: AssistanceRequest;
  get meta() { return categoryMeta(this.request.category); }
}
