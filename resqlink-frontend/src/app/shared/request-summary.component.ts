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
          <span class="muted">{{ meta.label }}</span>
          <h1>{{ request.title }}</h1>
        </div>
        <app-status-badge [value]="request.status" />
      </div>
      <p class="desc">{{ request.description }}</p>
      <dl class="facts">
        <div><dt>Location</dt><dd>{{ request.location }}</dd></div>
        <div><dt>Preferred date</dt><dd>{{ request.preferredDate | date: 'fullDate' }}</dd></div>
        <div><dt>Posted</dt><dd>{{ request.createdAt | date: 'medium' }}</dd></div>
      </dl>
    </section>`,
  styles: [`
    .pad { padding: clamp(1.25rem, 3vw, 2rem); }
    .head { display: flex; gap: 1rem; align-items: flex-start; flex-wrap: wrap; }
    .t { flex: 1; min-width: 200px; }
    h1 { font-size: clamp(1.6rem, 3.5vw, 2.2rem); margin: 0; overflow-wrap: anywhere; }
    .desc { margin: 1.5rem 0; font-size: 1.05rem; white-space: pre-line; overflow-wrap: anywhere; max-width: 70ch; }
    .facts { margin: 0; display: grid; grid-template-columns: repeat(auto-fit, minmax(180px, 1fr)); gap: 1rem; padding-top: 1.25rem; border-top: 1px solid var(--line); }
    dt { font-size: .85rem; font-weight: 600; color: var(--muted); }
    dd { margin: 0; font-weight: 600; }
  `]
})
export class RequestSummaryComponent {
  @Input({ required: true }) request!: AssistanceRequest;
  get meta() { return categoryMeta(this.request.category); }
}
