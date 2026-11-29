import {
  AfterViewInit,
  Component,
  ElementRef,
  OnDestroy,
  inject,
  signal
} from '@angular/core';
import { RouterLink } from '@angular/router';
import { MotionService, MotionSession } from '../../core/motion.service';
import { EditorialSvgComponent, EditorialSvgKind } from '../../shared/editorial-svg.component';

type PlaygroundTab = 'story' | 'tokens' | 'svgs';

@Component({
  selector: 'app-playground',
  standalone: true,
  imports: [RouterLink, EditorialSvgComponent],
  templateUrl: './playground.component.html',
  styleUrl: './playground.component.css'
})
export class PlaygroundComponent implements AfterViewInit, OnDestroy {
  private readonly host: ElementRef<HTMLElement> = inject(ElementRef);
  private readonly motion = inject(MotionService);
  private session: MotionSession | null = null;

  readonly activeTab = signal<PlaygroundTab>('story');

  readonly categories: { value: string; tag: string; label: string; hint: string; svg: EditorialSvgKind }[] = [
    {
      value: 'GROCERIES',
      tag: 'DAILY ESSENTIALS',
      label: 'Groceries & Meals',
      hint: 'Weekly food runs, pantry boxes, and fresh produce drop-offs.',
      svg: 'groceries'
    },
    {
      value: 'CLOTHES',
      tag: 'WARMTH',
      label: 'Warm Clothes',
      hint: 'Winter coats, blankets, and seasonal essentials for families.',
      svg: 'clothes'
    },
    {
      value: 'TUTORING',
      tag: 'LEARNING',
      label: 'Tutoring & Mentoring',
      hint: 'After-school homework help, reading, and language practice.',
      svg: 'tutoring'
    },
    {
      value: 'MEDICAL',
      tag: 'URGENT CARE',
      label: 'Medical & Transport',
      hint: 'Pharmacy pickups and safe rides to clinic appointments.',
      svg: 'medical'
    },
    {
      value: 'SHELTER',
      tag: 'HOME CARE',
      label: 'Shelter & Home',
      hint: 'Minor home repairs, weatherproofing, and practical setup.',
      svg: 'shelter'
    },
    {
      value: 'OTHER',
      tag: 'COMMUNITY',
      label: 'General Aid',
      hint: 'Pet care, tech setup, and everyday neighbor-to-neighbor help.',
      svg: 'general'
    }
  ];

  readonly voices = [
    {
      initials: 'EM',
      name: 'Elena M.',
      role: 'Beneficiary · District 4',
      bg: '#f4d7c7',
      quote: 'When I was recovering from surgery, a neighbor brought groceries within twenty minutes. Calm, respectful, zero awkwardness.'
    },
    {
      initials: 'KB',
      name: 'Karim B.',
      role: 'Volunteer · 18 interventions',
      bg: '#d8efef',
      quote: 'I filter by my neighborhood on Saturday mornings and pick one practical thing I can actually help with.'
    },
    {
      initials: 'SR',
      name: 'Sonia R.',
      role: 'Association Coordinator',
      bg: '#fde9c4',
      quote: 'ResQLink replaced scattered group chats with one clear dispatch flow our whole volunteer team trusts.'
    }
  ];

  ngAfterViewInit(): void {
    this.initMotion();
  }

  setTab(tab: PlaygroundTab): void {
    if (this.activeTab() === tab) return;
    this.activeTab.set(tab);
    this.destroyMotion();
    window.scrollTo({ top: 0, behavior: 'auto' });
    if (tab === 'story') {
      requestAnimationFrame(() => this.initMotion());
    }
  }

  private initMotion(): void {
    if (this.activeTab() !== 'story') return;
    const root = this.host.nativeElement;

    this.session = this.motion.createSession(
      root,
      ({ gsap, ScrollTrigger, mm }) => {
        mm.add('(prefers-reduced-motion: no-preference)', () => {
          // 1. Hero Entrance Timeline
          const heroTl = gsap.timeline({ defaults: { ease: 'power3.out' } });
          heroTl
            .from('.js-hero-stagger', {
              y: 28,
              opacity: 0,
              duration: 0.75,
              stagger: 0.1
            })
            .from(
              '.js-hero-art',
              {
                y: 34,
                opacity: 0,
                scale: 0.96,
                duration: 0.85
              },
              '-=0.55'
            )
            .from(
              ['.js-float-plane', '.js-float-chip'],
              {
                y: 18,
                opacity: 0,
                duration: 0.6,
                stagger: 0.12
              },
              '-=0.45'
            );

          // Ambient gentle float on hero paper plane & live chip
          gsap.to('.js-float-plane', {
            y: -10,
            rotation: 4,
            duration: 2.6,
            repeat: -1,
            yoyo: true,
            ease: 'sine.inOut'
          });
          gsap.to('.js-float-chip', {
            y: -7,
            duration: 3.1,
            repeat: -1,
            yoyo: true,
            ease: 'sine.inOut'
          });

          // 2. Overlapping Stats Sheet gentle rise
          gsap.from('.js-stats-sheet', {
            y: 44,
            opacity: 0.85,
            duration: 0.8,
            ease: 'power2.out',
            scrollTrigger: {
              trigger: '.js-stats-sheet',
              start: 'top 95%',
              end: 'top 65%',
              scrub: 0.6
            }
          });

          // 3. Stepped Story Cards + Scrubbed Dashed SVG Path & Paper Plane (Desktop)
          gsap.from('.js-step-item', {
            y: 32,
            opacity: 0,
            duration: 0.7,
            stagger: 0.16,
            ease: 'power3.out',
            scrollTrigger: {
              trigger: '.js-stepped-wrap',
              start: 'top 78%',
              once: true
            }
          });

          const trailMask = root.querySelector('.js-trail-mask') as SVGPathElement | null;
          const trailPath = root.querySelector('.js-trail-path') as SVGPathElement | null;
          const trailPlane = root.querySelector('.js-trail-plane') as SVGGElement | null;
          if (trailMask && trailPath && trailPlane && window.innerWidth > 960) {
            const len = trailMask.getTotalLength();
            gsap.set(trailMask, {
              strokeDasharray: len,
              strokeDashoffset: len
            });

            const trailTl = gsap.timeline({
              scrollTrigger: {
                trigger: '.js-stepped-wrap',
                start: 'top 76%',
                end: 'bottom 52%',
                scrub: 0.7
              }
            });

            trailTl
              .to(trailMask, { strokeDashoffset: 0, ease: 'none' }, 0)
              .to(
                trailPlane,
                {
                  motionPath: {
                    path: trailPath,
                    align: trailPath,
                    alignOrigin: [0.5, 0.5],
                    autoRotate: true
                  },
                  ease: 'none'
                },
                0
              );
          }

          // 4. Category Cards Staggered Reveal
          gsap.from('.js-cat-card', {
            y: 34,
            opacity: 0,
            duration: 0.65,
            stagger: 0.08,
            ease: 'power3.out',
            scrollTrigger: {
              trigger: '.cat-grid',
              start: 'top 90%',
              once: true
            }
          });

          // 5. Generic Editorial Reveals & Community Voices
          root.querySelectorAll('.js-reveal').forEach((el: Element) => {
            gsap.from(el, {
              y: 24,
              opacity: 0,
              duration: 0.65,
              ease: 'power3.out',
              scrollTrigger: {
                trigger: el,
                start: 'top 92%',
                once: true
              }
            });
          });

          gsap.from('.js-voice-card', {
            y: 28,
            opacity: 0,
            duration: 0.65,
            stagger: 0.1,
            ease: 'power3.out',
            scrollTrigger: {
              trigger: '.voices-grid',
              start: 'top 92%',
              once: true
            }
          });

          // 6. Signature Curtain-Reveal Gradient CTA Banner
          gsap.fromTo(
            '.js-cta-curtain',
            {
              clipPath: 'inset(12% 4% 12% 4% round 46px)',
              scale: 0.97
            },
            {
              clipPath: 'inset(0% 0% 0% 0% round 46px)',
              scale: 1,
              ease: 'power2.out',
              scrollTrigger: {
                trigger: '.cta-curtain-outer',
                start: 'top 92%',
                end: 'top 48%',
                scrub: 0.7
              }
            }
          );

          gsap.from('.js-cta-phone', {
            y: 36,
            opacity: 0,
            duration: 0.75,
            ease: 'power3.out',
            scrollTrigger: {
              trigger: '.cta-curtain-outer',
              start: 'top 88%',
              once: true
            }
          });

          // Refresh ScrollTrigger once all images finish laying out
          const imgs = Array.from(root.querySelectorAll('img'));
          imgs.forEach((img) => {
            if (!img.complete) {
              img.addEventListener('load', () => ScrollTrigger.refresh(), { once: true });
            }
          });
          setTimeout(() => ScrollTrigger.refresh(), 250);
          ScrollTrigger.refresh();
        });
      },
      { smoothScroll: false }
    );
  }

  private destroyMotion(): void {
    this.session?.destroy();
    this.session = null;
  }

  ngOnDestroy(): void {
    this.destroyMotion();
  }
}
