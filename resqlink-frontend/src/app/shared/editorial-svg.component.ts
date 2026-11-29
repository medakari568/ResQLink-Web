import { Component, Input } from '@angular/core';

export type EditorialSvgKind =
  | 'groceries'
  | 'clothes'
  | 'tutoring'
  | 'medical'
  | 'shelter'
  | 'general'
  | 'paper-plane'
  | 'phone-cta';

/**
 * Pure code-authored editorial line-art SVGs matching ResQLink's Circle-inspired aesthetic:
 * Crisp 2px deep ink (#13242e) strokes + flat coastal-teal (#16747d), warm peach (#eabfa9),
 * and sun amber (#f2b646) duotone fills with dedicated animatable classes for GSAP / CSS hover.
 */
@Component({
  selector: 'app-editorial-svg',
  standalone: true,
  template: `
    @switch (kind) {
      @case ('groceries') {
        <svg viewBox="0 0 140 120" fill="none" xmlns="http://www.w3.org/2000/svg" class="ed-svg ed-groceries">
          <circle cx="92" cy="78" r="34" fill="#eabfa9" opacity="0.45" />
          <g class="anim-float">
            <!-- Baguette & greens peeking out -->
            <rect x="44" y="20" width="16" height="44" rx="8" transform="rotate(-14 44 20)" fill="#f2b646" stroke="#13242e" stroke-width="2.2"/>
            <path d="M47 30l6 2M49 38l6 2" stroke="#13242e" stroke-width="1.8" stroke-linecap="round"/>
            <path d="M74 44c0-14 10-22 18-24-2 10-1 20-8 26" fill="#16747d" stroke="#13242e" stroke-width="2.2" stroke-linejoin="round"/>
            <circle cx="68" cy="40" r="9" fill="#d9483b" stroke="#13242e" stroke-width="2.2"/>
          </g>
          <!-- Grocery paper bag -->
          <path d="M36 48h64l-6 62H42L36 48z" fill="#fbf6f1" stroke="#13242e" stroke-width="2.4" stroke-linejoin="round"/>
          <path d="M54 48c0-10 6-15 14-15s14 5 14 15" stroke="#13242e" stroke-width="2.4" stroke-linecap="round"/>
          <path d="M50 74h36M56 84h24" stroke="#16747d" stroke-width="2.4" stroke-linecap="round"/>
        </svg>
      }

      @case ('clothes') {
        <svg viewBox="0 0 140 120" fill="none" xmlns="http://www.w3.org/2000/svg" class="ed-svg ed-clothes">
          <circle cx="84" cy="72" r="36" fill="#d8efef" />
          <g class="anim-tilt">
            <!-- Hanger -->
            <path d="M68 18c0-4 3-7 7-7s7 3 7 7c0 3-2 5-5 6l-2 1v5" stroke="#13242e" stroke-width="2.2" stroke-linecap="round"/>
            <!-- Cozy sweater -->
            <path d="M54 34l-26 16 10 18 14-8v44h46V60l14 8 10-18-26-16H54z" fill="#eabfa9" stroke="#13242e" stroke-width="2.4" stroke-linejoin="round"/>
            <path d="M62 34c3 7 23 7 26 0" fill="#fbf6f1" stroke="#13242e" stroke-width="2.2"/>
            <!-- Scarf stripe -->
            <path d="M52 56h46v12H52z" fill="#16747d" stroke="#13242e" stroke-width="2"/>
            <path d="M52 78h46" stroke="#13242e" stroke-width="2" stroke-dasharray="5 5"/>
          </g>
        </svg>
      }

      @case ('tutoring') {
        <svg viewBox="0 0 140 120" fill="none" xmlns="http://www.w3.org/2000/svg" class="ed-svg ed-tutoring">
          <circle cx="88" cy="74" r="34" fill="#f2b646" opacity="0.32" />
          <!-- Open book -->
          <path d="M24 44c16-4 34-2 46 8v52c-12-8-30-10-46-6V44z" fill="#fbf6f1" stroke="#13242e" stroke-width="2.4" stroke-linejoin="round"/>
          <path d="M116 44c-16-4-34-2-46 8v52c12-8 30-10 46-6V44z" fill="#d8efef" stroke="#13242e" stroke-width="2.4" stroke-linejoin="round"/>
          <path d="M34 58h24M34 69h20M34 80h24" stroke="#13242e" stroke-width="2" stroke-linecap="round"/>
          <path d="M82 58h22M82 69h18" stroke="#16747d" stroke-width="2.2" stroke-linecap="round"/>
          <!-- Floating pencil -->
          <g class="anim-float">
            <path d="M84 22l22-10 6 12-22 10-8-2 2-10z" fill="#eabfa9" stroke="#13242e" stroke-width="2.2" stroke-linejoin="round"/>
            <path d="M100 15l6 12" stroke="#13242e" stroke-width="2"/>
          </g>
        </svg>
      }

      @case ('medical') {
        <svg viewBox="0 0 140 120" fill="none" xmlns="http://www.w3.org/2000/svg" class="ed-svg ed-medical">
          <circle cx="86" cy="76" r="34" fill="#eabfa9" opacity="0.5" />
          <!-- Care kit box -->
          <rect x="28" y="42" width="84" height="62" rx="14" fill="#fbf6f1" stroke="#13242e" stroke-width="2.4"/>
          <path d="M52 42v-8a8 8 0 0 1 8-8h20a8 8 0 0 1 8 8v8" stroke="#13242e" stroke-width="2.4"/>
          <!-- Pulse / Cross -->
          <g class="anim-pulse">
            <rect x="63" y="56" width="14" height="34" rx="4" fill="#d9483b" stroke="#13242e" stroke-width="2"/>
            <rect x="53" y="66" width="34" height="14" rx="4" fill="#d9483b" stroke="#13242e" stroke-width="2"/>
          </g>
        </svg>
      }

      @case ('shelter') {
        <svg viewBox="0 0 140 120" fill="none" xmlns="http://www.w3.org/2000/svg" class="ed-svg ed-shelter">
          <circle cx="84" cy="74" r="36" fill="#d8efef" />
          <!-- Cozy house -->
          <path d="M26 60L70 24l44 36" stroke="#13242e" stroke-width="2.6" stroke-linecap="round" stroke-linejoin="round"/>
          <path d="M38 52v52h64V52" fill="#fbf6f1" stroke="#13242e" stroke-width="2.4" stroke-linejoin="round"/>
          <rect x="60" y="74" width="20" height="30" rx="10" fill="#16747d" stroke="#13242e" stroke-width="2.2"/>
          <g class="anim-float">
            <circle cx="70" cy="54" r="9" fill="#f2b646" stroke="#13242e" stroke-width="2.2"/>
          </g>
        </svg>
      }

      @case ('general') {
        <svg viewBox="0 0 140 120" fill="none" xmlns="http://www.w3.org/2000/svg" class="ed-svg ed-general">
          <circle cx="84" cy="72" r="36" fill="#eabfa9" opacity="0.45" />
          <g class="anim-spin-slow">
            <!-- Lifebuoy -->
            <circle cx="70" cy="64" r="34" fill="#fbf6f1" stroke="#13242e" stroke-width="2.4"/>
            <circle cx="70" cy="64" r="16" fill="#f8f2ec" stroke="#13242e" stroke-width="2.4"/>
            <path d="M62 31h16v17H62zM62 80h16v17H62zM37 56h17v16H37zM86 56h17v16H86z" fill="#d9483b" stroke="#13242e" stroke-width="2"/>
          </g>
        </svg>
      }

      @case ('paper-plane') {
        <svg viewBox="0 0 64 48" fill="none" xmlns="http://www.w3.org/2000/svg" class="ed-svg ed-plane">
          <path d="M4 22L58 6L38 42L26 28L4 22Z" fill="#fbf6f1" stroke="#13242e" stroke-width="2.2" stroke-linejoin="round"/>
          <path d="M58 6L26 28L28 40L34 32" fill="#eabfa9" stroke="#13242e" stroke-width="2.2" stroke-linejoin="round"/>
        </svg>
      }

      @case ('phone-cta') {
        <svg viewBox="0 0 240 310" fill="none" xmlns="http://www.w3.org/2000/svg" class="ed-svg ed-phone">
          <!-- Soft shadow plate -->
          <rect x="44" y="24" width="166" height="270" rx="28" fill="#13242e" opacity="0.16"/>
          <!-- Phone frame -->
          <rect x="34" y="14" width="166" height="270" rx="28" fill="#175c6e" stroke="#13242e" stroke-width="2.6"/>
          <rect x="86" y="24" width="62" height="7" rx="3.5" fill="#13242e" opacity="0.35"/>
          <!-- Inner editorial card -->
          <rect x="48" y="46" width="138" height="92" rx="16" fill="#fbf6f1" stroke="#13242e" stroke-width="2"/>
          <circle cx="72" cy="72" r="12" fill="#eabfa9" stroke="#13242e" stroke-width="1.8"/>
          <path d="M92 67h74M92 78h52" stroke="#13242e" stroke-width="2.2" stroke-linecap="round"/>
          <rect x="60" y="98" width="114" height="26" rx="13" fill="#d9483b"/>
          <path d="M84 111h66" stroke="#fbf6f1" stroke-width="2.4" stroke-linecap="round"/>
          <!-- Lower activity rows -->
          <rect x="48" y="152" width="138" height="46" rx="14" fill="#f8f2ec" opacity="0.92" stroke="#13242e" stroke-width="2"/>
          <circle cx="68" cy="175" r="8" fill="#16747d"/>
          <path d="M86 170h78M86 181h50" stroke="#13242e" stroke-width="2" stroke-linecap="round"/>
          <rect x="48" y="210" width="138" height="46" rx="14" fill="#eabfa9" stroke="#13242e" stroke-width="2"/>
          <circle cx="68" cy="233" r="8" fill="#f2b646" stroke="#13242e" stroke-width="1.8"/>
          <path d="M86 228h72M86 239h44" stroke="#13242e" stroke-width="2" stroke-linecap="round"/>
        </svg>
      }
    }
  `,
  styles: [`
    :host { display: inline-block; line-height: 0; }
    .ed-svg { width: 100%; height: 100%; overflow: visible; }
    .anim-float, .anim-tilt, .anim-pulse, .anim-spin-slow {
      transform-box: fill-box;
      transform-origin: center;
      transition: transform 0.45s cubic-bezier(0.22, 1, 0.36, 1);
    }
    :host-context(.cat-card:hover) .anim-float { transform: translateY(-6px) rotate(-3deg); }
    :host-context(.cat-card:hover) .anim-tilt { transform: rotate(-6deg) scale(1.04); }
    :host-context(.cat-card:hover) .anim-pulse { transform: scale(1.1); }
    :host-context(.cat-card:hover) .anim-spin-slow { transform: rotate(22deg) scale(1.04); }
  `]
})
export class EditorialSvgComponent {
  @Input({ required: true }) kind!: EditorialSvgKind;
}
