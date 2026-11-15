import { Component, Input } from '@angular/core';

@Component({
  selector: 'app-card-skeletons',
  standalone: true,
  template: `
    <div class="grid-cards" aria-busy="true" aria-label="Loading">
      @for (i of items; track i) {
        <div class="card sk">
          <div class="r"><div class="skeleton ic"></div><div class="skeleton l1"></div></div>
          <div class="skeleton l2"></div><div class="skeleton l3"></div>
        </div>
      }
    </div>`,
  styles: [`
    .sk { padding: 1.3rem; display: grid; gap: .8rem; }
    .r { display: flex; gap: .85rem; align-items: center; }
    .ic { width: 44px; height: 44px; border-radius: 14px; flex: none; }
    .l1 { height: 20px; flex: 1; } .l2 { height: 14px; } .l3 { height: 14px; width: 60%; }
  `]
})
export class CardSkeletonsComponent {
  @Input() count = 3;
  get items() { return Array.from({ length: this.count }, (_, i) => i); }
}
