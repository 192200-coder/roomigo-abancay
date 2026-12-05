import { Component, Inject, forwardRef, OnInit, OnDestroy, signal, computed } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { SrcsetPipe } from '../../../core/imagen-responsiva';
import { App } from '../../../app';
import { Room } from '../../../core/models';
import { SEASONAL_THEME } from '../../../seasonal-theme';
import { ChristmasEffectsComponent } from './christmas-effects.component';

@Component({
  selector: 'app-landing-hero',
  standalone: true,
  imports: [CommonModule, FormsModule, ChristmasEffectsComponent, SrcsetPipe],
  templateUrl: './landing-hero.component.html',
  styleUrls: ['./landing-hero.component.css', './landing-hero-styles-1.css', './landing-hero-styles-2.css', './landing-hero-responsive.css']
})
export class LandingHeroComponent implements OnInit, OnDestroy {
  readonly christmas = SEASONAL_THEME.christmas;
  // Índice actual de diapositiva en el Hero Showcase
  readonly currentIndex = signal<number>(0);
  
  // Pausa: con el cursor sobre el carrusel o con la pestaña en segundo plano
  private readonly hoverPaused = signal<boolean>(false);
  private readonly tabHidden = signal<boolean>(false);
  readonly isPaused = computed<boolean>(() => this.hoverPaused() || this.tabHidden());

  /**
   * Un solo reloj manda en la rotación y en la barra de progreso. Antes la barra era una animación CSS que se
   * repetía sola y el cambio de diapositiva un setInterval aparte: al pasar el cursor la barra se congelaba pero el
   * reloj seguía, y las flechas y los puntos no reiniciaban ninguno de los dos, así que se desfasaban.
   */
  private autoSlideTimer: ReturnType<typeof setTimeout> | null = null;
  readonly slideIntervalMs = 4500;
  /** Lo que le falta a la diapositiva actual y desde cuándo corre (para retomar donde quedó tras una pausa). */
  private remainingMs = this.slideIntervalMs;
  private cycleStartedAt = 0;
  /**
   * Diapositivas cuya foto ya se pidió. Las demás no llevan <img>: con loading="lazy" el navegador igual bajaba las
   * fotos de diapositivas ocultas a los lados (PageSpeed contó ~330 kB en la carga del inicio). Se conservan las ya
   * vistas para que la que sale no quede en blanco durante la transición.
   */
  private readonly visitedSlides = signal<ReadonlySet<number>>(new Set([0]));
  /** Cambia en cada diapositiva: la plantilla vuelve a crear la barra para que su animación empiece de cero. */
  readonly cycle = signal<number>(0);
  private readonly onVisibilityChange = () => {
    this.tabHidden.set(document.visibilityState === 'hidden');
    this.isPaused() ? this.holdCycle() : this.scheduleCycle();
  };

  /**
   * La rotación automática empieza cuando la página terminó de cargar: antes, el cambio de diapositiva a los
   * 4,5 s caía dentro de la medición del LCP y competía con la carga de la página.
   */
  readonly autoplayStarted = signal<boolean>(false);
  private readonly onWindowLoad = () => this.startAutoSlide();

  /**
   * Portada fija: siempre es la primera diapositiva, con una foto del sitio (WebP de 23–81 kB) que se pide con
   * prioridad alta desde el primer pintado. Los inmuebles llegan después por la API y se barajan, así que si la
   * primera diapositiva fuera uno de ellos el contenido principal (LCP) sería una foto distinta en cada carga,
   * descubierta tarde (JS → API → foto).
   */
  readonly portadaImage = '/images/landing/hero-room.jpg';

  // Fallbacks de alta fidelidad si aún no cargaron los datos del backend
  private readonly fallbackRooms: Room[] = [
    {
      id: 50,
      propertyId: 28,
      propertyDistrict: 'Centro',
      propertyCity: 'Abancay',
      propertyAddress: 'Jr. Lima 340, Plaza de Armas',
      title: 'Estudio Moderno a Pasos de Plaza de Armas y UTEA',
      description: 'Acogedor minidepartamento monoambiente en pleno centro de Abancay.',
      pricePerMonth: 550,
      depositPrice: 300,
      roomType: 'MINI_APARTMENT',
      status: 'AVAILABLE',
      privateBathroom: true,
      capacity: 2,
      offersWifi: true,
      acceptsPets: true,
      mainImageUrl: '/images/landing/room-c.jpg',
      publicationFeeAmount: 15,
      publicationFeePaid: true
    },
    {
      id: 48,
      propertyId: 27,
      propertyDistrict: 'Tamburco',
      propertyCity: 'Abancay',
      propertyAddress: 'Av. Universitaria 412, frente a UNAMBA',
      title: 'Habitación Universitaria Frente a UNAMBA',
      description: 'Habitación iluminada y tranquila para estudiantes con internet de alta velocidad.',
      pricePerMonth: 280,
      depositPrice: 150,
      roomType: 'ROOM',
      status: 'AVAILABLE',
      privateBathroom: true,
      capacity: 1,
      offersWifi: true,
      acceptsPets: false,
      mainImageUrl: '/images/landing/room-a.jpg',
      publicationFeeAmount: 10,
      publicationFeePaid: true
    },
    {
      id: 52,
      propertyId: 29,
      propertyDistrict: 'Patibamba',
      propertyCity: 'Abancay',
      propertyAddress: 'Av. Seoane 580, Patibamba Baja',
      title: 'Minidepartamento Familiar en Patibamba Baja',
      description: 'Hermoso departamento de 2 ambientes en zona residencial de Patibamba.',
      pricePerMonth: 650,
      depositPrice: 400,
      roomType: 'APARTMENT',
      status: 'AVAILABLE',
      privateBathroom: true,
      capacity: 3,
      offersWifi: true,
      acceptsPets: true,
      mainImageUrl: 'https://images.unsplash.com/photo-1502672260266-1c1ef2d93688?auto=format&fit=crop&w=800&q=80',
      publicationFeeAmount: 10,
      publicationFeePaid: true
    },
    {
      id: 49,
      propertyId: 27,
      propertyDistrict: 'Tamburco',
      propertyCity: 'Abancay',
      propertyAddress: 'Av. Universitaria 412, frente a UNAMBA',
      title: 'Cuarto Compartido Estudiantil UNAMBA',
      description: 'Habitación espaciosa para 2 estudiantes con agua caliente, luz y wifi.',
      pricePerMonth: 200,
      depositPrice: 100,
      roomType: 'ROOM',
      status: 'AVAILABLE',
      privateBathroom: false,
      capacity: 2,
      offersWifi: true,
      acceptsPets: false,
      mainImageUrl: '/images/landing/room-b.jpg',
      publicationFeeAmount: 10,
      publicationFeePaid: true
    }
  ];

  // Algoritmo: Priorizar quienes pagaron más (publicationFeeAmount) y rotación aleatoria
  readonly heroRooms = computed<Room[]>(() => {
    const all = this.app.rooms();
    const available = (all || []).filter(r => r.status === 'AVAILABLE');
    // Mientras llega el primer listado solo se ve la portada: así no se descargan las fotos de respaldo
    // para tirarlas un momento después (competían con la portada en la red del celular).
    if (available.length === 0 && this.app.loadingRooms()) {
      return [];
    }
    if (!available || available.length === 0) {
      return this.fallbackRooms;
    }

    // 1. Quienes pagan más se muestran en la cabecera (tarifa de publicación más alta)
    // 2. Mezclado aleatorio dentro del mismo tramo para que roten justamente
    const tierPremium = available.filter(r => (r.publicationFeeAmount || 0) >= 15);
    const tierStandard = available.filter(r => (r.publicationFeeAmount || 0) > 0 && (r.publicationFeeAmount || 0) < 15);
    const tierRegular = available.filter(r => !(r.publicationFeeAmount && r.publicationFeeAmount > 0));

    const shuffle = (list: Room[]) => {
      const copy = [...list];
      for (let i = copy.length - 1; i > 0; i--) {
        const j = Math.floor(Math.random() * (i + 1));
        [copy[i], copy[j]] = [copy[j], copy[i]];
      }
      return copy;
    };

    const ordered = [
      ...shuffle(tierPremium),
      ...shuffle(tierStandard),
      ...shuffle(tierRegular)
    ];

    // Tomamos hasta 8 cuartos destacados para la rotación del Hero
    return ordered.slice(0, 8);
  });

  /** Diapositivas en total: la portada más los inmuebles. */
  readonly totalSlides = computed<number>(() => 1 + this.heroRooms().length);

  // Índice seguro que nunca se sale de rango (0 = portada; 1..n = inmuebles)
  readonly currentIndexSafe = computed<number>(() => {
    const total = this.totalSlides();
    if (total === 0) return 0;
    const cur = this.currentIndex();
    return ((cur % total) + total) % total;
  });

  constructor(@Inject(forwardRef(() => App)) public app: App) {}

  ngOnInit(): void {
    if (typeof window === 'undefined') return;
    if (document.readyState === 'complete') {
      this.startAutoSlide();
    } else {
      window.addEventListener('load', this.onWindowLoad, { once: true });
    }
    document.addEventListener('visibilitychange', this.onVisibilityChange);
  }

  ngOnDestroy(): void {
    if (typeof window !== 'undefined') {
      window.removeEventListener('load', this.onWindowLoad);
      document.removeEventListener('visibilitychange', this.onVisibilityChange);
    }
    this.stopAutoSlide();
  }

  startAutoSlide(): void {
    this.autoplayStarted.set(true);
    this.restartCycle();
  }

  stopAutoSlide(): void {
    if (this.autoSlideTimer) {
      clearTimeout(this.autoSlideTimer);
      this.autoSlideTimer = null;
    }
  }

  /**
   * ¿Se pide ya la foto de esta diapositiva? La visible y las ya vistas, sí. La siguiente, solo cuando la página
   * terminó de cargar (empezó la rotación), para que no compita con la portada; tiene 4,5 s para llegar.
   */
  isSlideLoaded(index: number): boolean {
    const current = this.currentIndexSafe();
    if (index === current || this.visitedSlides().has(index)) return true;
    return this.autoplayStarted() && index === (current + 1) % this.totalSlides();
  }

  /** Diapositiva nueva: la cuenta y la barra vuelven a empezar (si sigue en pausa, esperan quietas en cero). */
  private restartCycle(): void {
    const current = this.currentIndexSafe();
    if (!this.visitedSlides().has(current)) this.visitedSlides.update(set => new Set(set).add(current));
    if (!this.autoplayStarted()) return;
    this.remainingMs = this.slideIntervalMs;
    this.cycle.update(n => n + 1);
    this.scheduleCycle();
  }

  /** Programa el paso a la siguiente diapositiva con lo que le falta a la actual. */
  private scheduleCycle(): void {
    this.stopAutoSlide();
    if (!this.autoplayStarted() || this.isPaused()) return;
    this.cycleStartedAt = performance.now();
    this.autoSlideTimer = setTimeout(() => {
      this.autoSlideTimer = null;
      this.nextSlide();
    }, this.remainingMs);
  }

  /**
   * La barra empezó a moverse de verdad. Una animación CSS arranca en el siguiente cuadro pintado, que puede tardar
   * si la página está ocupada (la primera vuelta, mientras llegan las fotos); la cuenta vuelve a empezar con ella
   * para que lleguen juntas al final. En celular la barra está oculta y no hay evento: manda solo la cuenta.
   */
  onTimerBarStart(): void {
    if (!this.autoSlideTimer || this.remainingMs !== this.slideIntervalMs) return;
    this.scheduleCycle();
  }

  /** Detiene la cuenta y guarda lo que falta; la barra se congela en el mismo punto (clase is-paused). */
  private holdCycle(): void {
    if (!this.autoSlideTimer) return;
    this.stopAutoSlide();
    this.remainingMs = Math.max(0, this.remainingMs - (performance.now() - this.cycleStartedAt));
  }

  pauseCarousel(): void {
    this.hoverPaused.set(true);
    this.holdCycle();
  }

  resumeCarousel(): void {
    this.hoverPaused.set(false);
    this.scheduleCycle();
  }

  nextSlide(): void {
    const total = this.totalSlides();
    if (total === 0) return;
    this.currentIndex.update(i => (i + 1) % total);
    this.restartCycle();
  }

  prevSlide(): void {
    const total = this.totalSlides();
    if (total === 0) return;
    this.currentIndex.update(i => (i - 1 + total) % total);
    this.restartCycle();
  }

  goToSlide(index: number): void {
    const total = this.totalSlides();
    if (index >= 0 && index < total) {
      this.currentIndex.set(index);
      this.restartCycle();
    }
  }

  getRoomImage(room: Room, index: number): string {
    if (room.mainImageUrl && room.mainImageUrl.trim() !== '') {
      return room.mainImageUrl;
    }
    const fallbacks = [
      '/images/landing/room-a.jpg',
      '/images/landing/room-b.jpg',
      '/images/landing/room-c.jpg',
      '/images/landing/hero-room.jpg'
    ];
    return fallbacks[index % fallbacks.length];
  }

  handleImageError(event: Event, index: number): void {
    const img = event.target as HTMLImageElement;
    if (img) {
      const fallbacks = [
        '/images/landing/room-c.jpg',
        '/images/landing/room-b.jpg',
        '/images/landing/room-a.jpg',
        '/images/landing/hero-room.jpg'
      ];
      img.src = fallbacks[index % fallbacks.length];
    }
  }

  onSelectRoom(room: Room): void {
    this.app.openRoomDetails(room);
  }

  /** La portada lleva al listado de cuartos del inicio. */
  onSelectPortada(): void {
    this.app.scrollToSection('cuartos-section');
  }
}
