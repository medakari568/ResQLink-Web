import { DatePipe } from '@angular/common';
import { AfterViewInit, Component, ElementRef, OnDestroy, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { catchError, of } from 'rxjs';
import { AssistanceRequest, CATEGORIES, RequestCategory } from '../../core/models';
import { MotionService, MotionSession } from '../../core/motion.service';
import { RequestApi } from '../../core/request.service';
import { EditorialSvgComponent, EditorialSvgKind } from '../../shared/editorial-svg.component';

@Component({
  selector: 'app-home',
  standalone: true,
  imports: [RouterLink, DatePipe, EditorialSvgComponent],
  templateUrl: './home.component.html',
  styleUrl: './home.component.css'
})
export class HomeComponent implements OnInit, AfterViewInit, OnDestroy {
  private readonly api = inject(RequestApi);
  private readonly host: ElementRef<HTMLElement> = inject(ElementRef);
  private readonly motion = inject(MotionService);
  private session: MotionSession | null = null;

  readonly categories = CATEGORIES;
  readonly latest = signal<AssistanceRequest | null>(null);

  readonly steps = [
    {
      num: '01',
      title: 'Post your request',
      text: 'Choose a category, describe what you need, and say where and when in about two minutes.'
    },
    {
      num: '02',
      title: 'Volunteers offer help',
      text: 'People nearby and local associations read your request and send calm, direct offers.'
    },
    {
      num: '03',
      title: 'Choose who to trust & receive help',
      text: 'Compare offers, pick one volunteer, coordinate safely in-app, and mark the handoff complete.'
    }
  ];

  readonly voices = [
    {
      initials: 'EM',
      name: 'Elena M.',
      role: 'Beneficiary · District 4',
      bg: '#f4d7c7',
      quote: 'When I was recovering at home, a neighbor brought groceries the same afternoon. Calm, respectful, zero awkwardness.'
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
      bg: '#fdeec9',
      quote: 'ResQLink replaced scattered group chats with one clear dispatch flow our whole volunteer team trusts.'
    }
  ];

  ngOnInit(): void {
    this.api.getAvailable().pipe(catchError(() => of(null))).subscribe(list => {
      if (!list) return;
      const newest = [...list].sort((a, b) => b.createdAt.localeCompare(a.createdAt))[0];
      this.latest.set(newest ?? null);
    });
  }

  ngAfterViewInit(): void {
    const root = this.host.nativeElement;

    this.session = this.motion.createSession(
      root,
      ({ gsap, ScrollTrigger, mm }) => {
        mm.add('(prefers-reduced-motion: no-preference)', () => {
          // 1. Hero Entrance (fast settle so CTAs are crisp immediately)
          const heroTl = gsap.timeline({ defaults: { ease: 'power3.out' } });
          heroTl
            .from('.js-hero-stagger', { y: 16, opacity: 0, duration: 0.36, stagger: 0.04, clearProps: 'transform,opacity' })
            .from('.js-hero-art', { y: 18, opacity: 0, scale: 0.97, duration: 0.45, clearProps: 'transform,opacity' }, '-=0.28')
            .from(['.js-float-plane', '.js-float-chip'], { y: 12, opacity: 0, duration: 0.36, stagger: 0.06, clearProps: 'transform,opacity' }, '-=0.25');

          gsap.to('.js-float-plane', { y: -10, rotation: 4, duration: 2.6, repeat: -1, yoyo: true, ease: 'sine.inOut' });
          gsap.to('.js-float-chip', { y: -6, duration: 3.1, repeat: -1, yoyo: true, ease: 'sine.inOut' });

          // 2. Overlapping Stats Sheet gentle rise
          gsap.from('.js-stats-sheet', {
            y: 40,
            opacity: 0.88,
            ease: 'power2.out',
            scrollTrigger: { trigger: '.js-stats-sheet', start: 'top 95%', end: 'top 65%', scrub: 0.6 }
          });

          // 3. Stepped Story Cards + Scrubbed Dashed SVG Path & Paper Plane
          root.querySelectorAll('.js-step-item').forEach((item: Element, idx: number) => {
            gsap.from(item, {
              y: 18,
              opacity: 0,
              duration: 0.42,
              delay: idx * 0.06,
              ease: 'power3.out',
              clearProps: 'transform,opacity',
              scrollTrigger: { trigger: item, start: 'top 98%', once: true }
            });
          });

          const trailMask = root.querySelector('.js-trail-mask') as SVGPathElement | null;
          const trailPath = root.querySelector('.js-trail-path') as SVGPathElement | null;
          const trailPlane = root.querySelector('.js-trail-plane') as SVGGElement | null;
          if (trailMask && trailPath && trailPlane && window.innerWidth > 960) {
            const len = trailMask.getTotalLength();
            gsap.set(trailMask, { strokeDasharray: len, strokeDashoffset: len });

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
            y: 32,
            opacity: 0,
            duration: 0.65,
            stagger: 0.08,
            ease: 'power3.out',
            scrollTrigger: { trigger: '.cat-grid', start: 'top 90%', once: true }
          });

          // 5. Editorial Reveals & Community Voices
          root.querySelectorAll('.js-reveal').forEach((el: Element) => {
            gsap.from(el, {
              y: 24,
              opacity: 0,
              duration: 0.65,
              ease: 'power3.out',
              scrollTrigger: { trigger: el, start: 'top 92%', once: true }
            });
          });

          gsap.from('.js-voice-card', {
            y: 28,
            opacity: 0,
            duration: 0.65,
            stagger: 0.1,
            ease: 'power3.out',
            scrollTrigger: { trigger: '.voices-grid', start: 'top 92%', once: true }
          });

          // 6. Signature Curtain-Reveal CTA Banner
          gsap.fromTo(
            '.js-cta-curtain',
            { clipPath: 'inset(12% 4% 12% 4% round 46px)', scale: 0.97 },
            {
              clipPath: 'inset(0% 0% 0% 0% round 46px)',
              scale: 1,
              ease: 'power2.out',
              scrollTrigger: { trigger: '.cta-curtain-outer', start: 'top 92%', end: 'top 48%', scrub: 0.7 }
            }
          );

          gsap.from('.js-cta-phone', {
            y: 36,
            opacity: 0,
            duration: 0.75,
            ease: 'power3.out',
            scrollTrigger: { trigger: '.cta-curtain-outer', start: 'top 88%', once: true }
          });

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

  ngOnDestroy(): void {
    this.session?.destroy();
    this.session = null;
  }

  categorySvg(c: RequestCategory): EditorialSvgKind {
    switch (c) {
      case 'GROCERIES': return 'groceries';
      case 'CLOTHING': return 'clothes';
      case 'TUTORING': return 'tutoring';
      default: return 'general';
    }
  }

  categoryTag(c: RequestCategory): string {
    switch (c) {
      case 'GROCERIES': return 'DAILY ESSENTIALS';
      case 'CLOTHING': return 'WARMTH';
      case 'TUTORING': return 'LEARNING';
      default: return 'COMMUNITY';
    }
  }
}
