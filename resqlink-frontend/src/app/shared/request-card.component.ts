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
        <app-category-icon [category]="request.category" [size]="44" />
        <div class="titles">
          <span class="cat" [style.background]="meta.tint" [style.color]="meta.color">{{ meta.label }}</span>
          <h3><a [routerLink]="link">{{ request.title }}</a></h3>
        </div>
        @if (showStatus) { <app-status-badge class="status" [value]="request.status" /> }
      </header>
      <p class="desc">{{ request.description }}</p>
      <dl class="facts">
        <div><dt>Where</dt><dd>{{ request.location }}</dd></div>
        <div><dt>When</dt><dd>{{ request.preferredDate | date: 'EEE d MMM y' }}</dd></div>
      </dl>
      <footer class="foot"><ng-content /></footer>
    </article>`,
  styles: [`
    .rc {
      display: flex;
      flex-direction: column;
      gap: 1rem;
      padding: 1.5rem;
      height: 100%;
      border-radius: var(--radius-card);
      transition:
        transform 0.28s var(--ease-editorial),
        box-shadow 0.28s var(--ease-editorial),
        border-color 0.28s var(--ease-editorial);
    }
    .rc:hover {
      transform: translateY(-4px);
      box-shadow: var(--shadow-md);
      border-color: var(--peach);
    }
    .top { display: flex; gap: 0.9rem; align-items: flex-start; }
    .titles { flex: 1; min-width: 0; display: grid; gap: 0.35rem; justify-items: start; }
    .status { flex: none; }
    .cat {
      display: inline-flex;
      align-items: center;
      padding: 0.18rem 0.62rem;
      border-radius: 999px;
      font-size: 0.74rem;
      font-weight: 700;
      letter-spacing: 0.02em;
      line-height: 1.3;
    }
    h3 {
      margin: 0;
      font-size: 1.15rem;
      line-height: 1.25;
      overflow-wrap: anywhere;
    }
    h3 a {
      color: var(--ink);
      text-decoration: none;
      transition: color 0.2s var(--ease-editorial);
    }
    h3 a:hover { color: var(--teal); text-decoration: underline; text-underline-offset: 3px; }
    .desc {
      margin: 0;
      color: var(--muted);
      font-size: 0.95rem;
      line-height: 1.55;
      display: -webkit-box;
      -webkit-line-clamp: 3;
      -webkit-box-orient: vertical;
      overflow: hidden;
      overflow-wrap: anywhere;
    }
    .facts {
      margin: 0;
      display: grid;
      grid-template-columns: 1fr 1fr;
      gap: 0.75rem;
      padding: 0.75rem 0.95rem;
      border-radius: 14px;
      background: var(--bg);
      border: 1px solid var(--line);
    }
    .facts dt {
      font-size: 0.72rem;
      font-weight: 700;
      text-transform: uppercase;
      letter-spacing: 0.05em;
      color: var(--muted);
      margin-bottom: 0.15rem;
    }
    .facts dd {
      margin: 0;
      font-size: 0.9rem;
      font-weight: 600;
      color: var(--ink);
      overflow-wrap: anywhere;
    }
    .foot {
      margin-top: auto;
      padding-top: 0.9rem;
      border-top: 1px solid var(--line);
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: 0.6rem;
    }
    .foot:empty { display: none; }
  `]
})
export class RequestCardComponent {
  @Input({ required: true }) request!: AssistanceRequest;
  @Input({ required: true }) link!: string | any[];
  @Input() showStatus = true;
  get meta() { return categoryMeta(this.request.category); }
}
