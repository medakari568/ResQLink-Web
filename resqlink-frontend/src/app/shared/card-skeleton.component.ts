import { Component, Input } from '@angular/core';

@Component({
  selector: 'app-card-skeletons',
  standalone: true,
  template: `
    <div class="grid-cards" aria-busy="true" aria-label="Loading">
      @for (i of items; track i) {
        <div class="card sk">
          <div class="r">
            <div class="skeleton ic"></div>
            <div class="col">
              <div class="skeleton pill"></div>
              <div class="skeleton l1"></div>
            </div>
          </div>
          <div class="skeleton l2"></div>
          <div class="skeleton l3"></div>
          <div class="sk-facts">
            <div class="skeleton f1"></div>
            <div class="skeleton f1"></div>
          </div>
        </div>
      }
    </div>`,
  styles: [`
    .sk {
      padding: 1.5rem;
      border-radius: var(--radius-card);
      display: grid;
      gap: 0.9rem;
    }
    .r { display: flex; gap: 0.9rem; align-items: center; }
    .ic { width: 44px; height: 44px; border-radius: 14px; flex: none; }
    .col { flex: 1; display: grid; gap: 0.45rem; }
    .pill { height: 18px; width: 34%; border-radius: 999px; }
    .l1 { height: 20px; width: 88%; }
    .l2 { height: 14px; width: 100%; }
    .l3 { height: 14px; width: 64%; }
    .sk-facts {
      display: grid;
      grid-template-columns: 1fr 1fr;
      gap: 0.75rem;
      padding: 0.75rem 0.95rem;
      border-radius: 14px;
      background: var(--bg);
      border: 1px solid var(--line);
    }
    .f1 { height: 28px; border-radius: 10px; }
  `]
})
export class CardSkeletonsComponent {
  @Input() count = 3;
  get items() { return Array.from({ length: this.count }, (_, i) => i); }
}
