import { DatePipe } from '@angular/common';
import { Component, Input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AssistanceRequest, categoryMeta } from '../core/models';
import { CategoryIconComponent } from './category-icon.component';
import { StatusBadgeComponent } from './status-badge.component';

@Component({
  selector: 'app-request-card',
  standalone: true,
  imports: [RouterLink, DatePipe, CategoryIconComponent, StatusBadgeComponent],
  template: `
    <article class="card rc">
      <header class="top">
        <app-category-icon [category]="request.category" />
        <div class="titles">
          <span class="cat">{{ meta.label }}</span>
          <h3><a [routerLink]="link">{{ request.title }}</a></h3>
        </div>
        @if (showStatus) { <app-status-badge [value]="request.status" /> }
      </header>
      <p class="desc">{{ request.description }}</p>
      <dl class="facts">
        <div><dt>Where</dt><dd>{{ request.location }}</dd></div>
        <div><dt>When</dt><dd>{{ request.preferredDate | date: 'EEE d MMM y' }}</dd></div>
      </dl>
      <footer class="foot"><ng-content /></footer>
    </article>`,
  styles: [`
    .rc { display: flex; flex-direction: column; gap: .9rem; padding: 1.3rem; height: 100%; transition: box-shadow .15s, border-color .15s; }
    .rc:hover { box-shadow: var(--shadow-md); border-color: #b8ccd4; }
    .top { display: flex; gap: .85rem; align-items: flex-start; }
    .titles { flex: 1; min-width: 0; }
    .cat { font-size: .85rem; font-weight: 600; color: var(--muted); }
    h3 { margin: 0; font-size: 1.15rem; overflow-wrap: anywhere; }
    h3 a { color: var(--ink); text-decoration: none; }
    h3 a:hover { color: var(--teal); text-decoration: underline; }
    .desc { margin: 0; color: var(--muted); display: -webkit-box; -webkit-line-clamp: 3; -webkit-box-orient: vertical; overflow: hidden; overflow-wrap: anywhere; }
    .facts { margin: 0; display: grid; grid-template-columns: 1fr 1fr; gap: .75rem; padding-top: .9rem; border-top: 1px solid var(--line); }
    .facts dt { font-size: .8rem; font-weight: 600; color: var(--muted); }
    .facts dd { margin: 0; font-weight: 600; overflow-wrap: anywhere; }
    .foot { margin-top: auto; display: flex; flex-wrap: wrap; gap: .5rem; }
    .foot:empty { display: none; }
  `]
})
export class RequestCardComponent {
  @Input({ required: true }) request!: AssistanceRequest;
  @Input({ required: true }) link!: string | any[];
  @Input() showStatus = true;
  get meta() { return categoryMeta(this.request.category); }
}
