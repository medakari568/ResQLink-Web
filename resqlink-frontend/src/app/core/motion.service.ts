import { Injectable, PLATFORM_ID, inject } from '@angular/core';
import { isPlatformBrowser } from '@angular/common';
import gsap from 'gsap';
import { ScrollTrigger } from 'gsap/ScrollTrigger';
import { MotionPathPlugin } from 'gsap/MotionPathPlugin';
import Lenis from 'lenis';

export interface MotionSession {
  gsap: typeof gsap;
  ScrollTrigger: typeof ScrollTrigger;
  mm: gsap.MatchMedia;
  refresh: () => void;
  destroy: () => void;
}

@Injectable({ providedIn: 'root' })
export class MotionService {
  private readonly platformId = inject(PLATFORM_ID);
  private registered = false;

  private ensureRegistered(): boolean {
    if (!isPlatformBrowser(this.platformId)) return false;
    if (!this.registered) {
      gsap.registerPlugin(ScrollTrigger, MotionPathPlugin);
      this.registered = true;
    }
    return true;
  }

  prefersReducedMotion(): boolean {
    if (!isPlatformBrowser(this.platformId)) return true;
    return window.matchMedia('(prefers-reduced-motion: reduce)').matches;
  }

  /**
   * Starts a scoped GSAP + ScrollTrigger + optional Lenis session for a component.
   * Always call session.destroy() inside ngOnDestroy to prevent trigger leaks across Angular routes.
   */
  createSession(
    scope: HTMLElement,
    setup: (ctx: { gsap: typeof gsap; ScrollTrigger: typeof ScrollTrigger; mm: gsap.MatchMedia }) => void,
    options: { smoothScroll?: boolean } = {}
  ): MotionSession {
    if (!this.ensureRegistered()) {
      return {
        gsap,
        ScrollTrigger,
        mm: gsap.matchMedia(),
        refresh: () => {},
        destroy: () => {}
      };
    }

    let lenis: Lenis | null = null;
    let rafTick: ((time: number) => void) | null = null;

    if (options.smoothScroll && !this.prefersReducedMotion()) {
      lenis = new Lenis({
        duration: 1.15,
        easing: (t: number) => Math.min(1, 1.001 - Math.pow(2, -10 * t)),
        smoothWheel: true,
        touchMultiplier: 1.5
      });

      lenis.on('scroll', ScrollTrigger.update);
      rafTick = (time: number) => {
        lenis?.raf(time * 1000);
      };
      gsap.ticker.add(rafTick);
      gsap.ticker.lagSmoothing(0);
    }

    const mm = gsap.matchMedia();
    const ctx = gsap.context(() => {
      setup({ gsap, ScrollTrigger, mm });
    }, scope);

    const refresh = () => ScrollTrigger.refresh();

    if (typeof document !== 'undefined' && document.fonts?.ready) {
      document.fonts.ready.then(() => {
        ScrollTrigger.refresh();
      });
    }

    const destroy = () => {
      mm.revert();
      ctx.revert();
      if (rafTick) {
        gsap.ticker.remove(rafTick);
        rafTick = null;
      }
      if (lenis) {
        lenis.destroy();
        lenis = null;
      }
    };

    return { gsap, ScrollTrigger, mm, refresh, destroy };
  }
}
