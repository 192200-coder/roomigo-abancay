export type UserRole = 'ROLE_ADMIN' | 'ROLE_OWNER' | 'ROLE_TENANT';
/** Tipo de inmueble, orientado al público: cuarto (estudiantes), minidepartamento (parejas),
 * departamento (familias grandes) o casa entera. */
export type RoomType = 'ROOM' | 'MINI_APARTMENT' | 'APARTMENT' | 'HOUSE';
/** Alquiler mensual o venta. */
export type ListingOperation = 'RENT' | 'SALE';
export type RoomStatus = 'PENDING_APPROVAL' | 'AVAILABLE' | 'RENTED' | 'OCCUPIED' | 'MAINTENANCE' | 'REJECTED' | 'SOLD';
/** Qué muestra cada foto. Fachada, habitación y baño son obligatorias. */
export type PhotoCategory = 'FACADE' | 'ROOM' | 'BATHROOM' | 'LIVING_KITCHEN' | 'OTHER';

export interface RoomPhoto {
  url: string;
  category: PhotoCategory;
}

// Traducciones oficiales de estados en español para toda la aplicación
export const ROOM_STATUS_LABELS: Record<RoomStatus, string> = {
  AVAILABLE: 'Disponible',
  OCCUPIED: 'Ocupado',
  RENTED: 'Alquilado',
  PENDING_APPROVAL: 'Pendiente de Aprobación',
  MAINTENANCE: 'Oculta',
  REJECTED: 'Rechazado',
  SOLD: 'Vendido'
};

export type RoomStatusEs = 'Disponible' | 'Ocupado' | 'Alquilado' | 'Pendiente de Aprobación' | 'Oculta' | 'Rechazado';

/**
 * Estados cuya ficha no es pública: en revisión, rechazada u oculta por su propietario (MAINTENANCE). El detalle
 * público (GET /rooms/{id}) responde 404; el propietario y el administrador la leen con GET /rooms/{id}/manage.
 */
export const NOT_PUBLIC_ROOM_STATUSES: readonly RoomStatus[] = ['PENDING_APPROVAL', 'REJECTED', 'MAINTENANCE'];

export function isPublicRoomStatus(status?: RoomStatus | null): boolean {
  return !status || !NOT_PUBLIC_ROOM_STATUSES.includes(status);
}
export type ReservationStatus = 'PENDING' | 'CONFIRMED' | 'REJECTED' | 'CANCELLED' | 'COMPLETED';

export interface User {
  id: number;
  firstName: string;
  lastName: string;
  email: string;
  phone?: string;
  profileImage?: string;
  role: string;
  status: string;
  createdAt?: string;
  /** Solo en la lista del administrador: motivo anotado al suspender. */
  suspensionReason?: string | null;
  /** Solo en la lista del administrador: publicaciones que tiene como propietario. */
  publicationCount?: number;
}

/** Acciones del administrador que guarda la bitácora (GET /admin/activity). */
export type AdminActionType =
  | 'ROOM_APPROVED' | 'ROOM_REJECTED' | 'ROOM_EDITED' | 'ROOM_STATUS_CHANGED' | 'ROOM_LOCATION_CHANGED' | 'ROOM_DELETED'
  | 'USER_SUSPENDED' | 'USER_REACTIVATED' | 'USER_ROLE_CHANGED' | 'PUBLICATION_FEE_UPDATED' | 'REVIEW_DELETED'
  | 'REFUND_MARKED';

/** Una opinión en la moderación del administrador (GET /admin/reviews). */
export interface AdminReview {
  id: number;
  roomId: number;
  roomTitle: string;
  authorName: string;
  authorEmail?: string | null;
  rating: number;
  comment?: string | null;
  status: 'PUBLISHED' | 'REMOVED';
  createdAt: string;
}

export interface AdminAction {
  id: number;
  adminEmail: string;
  action: AdminActionType;
  targetType: 'ROOM' | 'USER' | 'REVIEW' | 'PAYMENT' | 'SETTINGS';
  targetId?: number | null;
  targetLabel?: string | null;
  detail?: string | null;
  createdAt: string;
}


export interface AuthResponse {
  accessToken: string;
  tokenType: string;
  user: User;
}

export interface Property {
  id: number;
  title: string;
  description: string;
  address: string;
  city: string;
  district?: string;
  country: string;
  latitude?: number | null;
  longitude?: number | null;
  owner?: User;
  createdAt?: string;
}

export interface PropertyRequest {
  title: string;
  description: string;
  address: string;
  city: string;
  country: string;
  latitude?: number;
  longitude?: number;
}

export interface Room {
  id: number;
  propertyId: number;
  propertyCity?: string;
  propertyDistrict?: string;
  propertyAddress?: string;
  latitude?: number | null;
  longitude?: number | null;
  title: string;
  description: string;
  /** Alquiler o venta (las publicaciones antiguas llegan como RENT). */
  operation?: ListingOperation;
  /** Renta mensual; null en venta. */
  pricePerMonth: number;
  /** Depósito de garantía; null en venta. */
  depositPrice: number;
  /** Precio de venta; null en alquiler. */
  salePrice?: number | null;
  roomType: RoomType;
  status: RoomStatus;
  privateBathroom: boolean;
  capacity: number;
  /** Área construida (o del cuarto) en m². */
  sizeSqm?: number;
  landAreaSqm?: number | null;
  bedrooms?: number | null;
  bathrooms?: number | null;
  /** Galería completa con categorías: solo viene en el detalle (GET /rooms/{id}). */
  photos?: RoomPhoto[] | null;
  offersWifi: boolean;
  acceptsPets: boolean;
  mainImageUrl?: string;
  averageRating?: number;
  totalReviews?: number;
  publicationFeePaid?: boolean;
  paymentMethod?: string;
  paymentReference?: string;
  publicationFeeAmount?: number;
  ownerName?: string;
  ownerEmail?: string;
  ownerPhone?: string;
  createdAt?: string;
}

export interface RoomRequest {
  propertyId: number;
  latitude?: number;
  longitude?: number;
  title: string;
  description: string;
  operation: ListingOperation;
  pricePerMonth?: number | null;
  depositPrice?: number | null;
  salePrice?: number | null;
  roomType: RoomType;
  privateBathroom: boolean;
  capacity: number;
  sizeSqm?: number | null;
  landAreaSqm?: number | null;
  bedrooms?: number | null;
  bathrooms?: number | null;
  offersWifi: boolean;
  acceptsPets: boolean;
  mainImageUrl?: string;
  /** Al crear: obligatorio (fachada + habitación + baño). Al editar: omitir conserva las actuales. */
  photos?: RoomPhoto[];
  paymentMethod?: string;
  paymentReference?: string;
  status?: RoomStatus | string;
}

export interface AdminStats {
  totalRooms: number;
  pendingRooms: number;
  availableRooms: number;
  totalUsers: number;
  totalProperties: number;
  totalReservations: number;
  totalFeesCollected: number;
  city: string;
}

export interface RoomFilter {
  city?: string;
  district?: string;
  minPrice?: number;
  maxPrice?: number;
  operation?: ListingOperation;
  roomType?: RoomType;
  minBedrooms?: number;
  privateBathroom?: boolean;
  offersWifi?: boolean;
  acceptsPets?: boolean;
  minRating?: number;
}

export interface Booking {
  id: number;
  room: Room;
  tenant: User;
  startDate: string;
  endDate: string;
  /** Duración contratada en meses (endDate = startDate + months). */
  months?: number;
  /** Valor total del contrato: renta × meses + depósito. */
  totalPrice: number;
  /** Primer mes + depósito: lo que se cobra al pagar la reserva aprobada. */
  initialPayment?: number;
  /** Estado del pago por Mercado Pago (null si aún no se inició). */
  paymentStatus?: PaymentStatus | null;
  status: ReservationStatus;
  notes?: string;
  createdAt?: string;
  /** Solo en «Mis reservas»: ya puede calificar (estadía iniciada o concluida y sin opinión). */
  canReview?: boolean;
  /** Solo en «Mis reservas»: estrellas de su opinión, si ya calificó. */
  reviewRating?: number | null;
  /** Solo en «Mis reservas»: PUBLISHED o REMOVED (retirada por el administrador). */
  reviewStatus?: 'PUBLISHED' | 'REMOVED' | null;
  /** Solo en «Solicitudes» del propietario: puede concluirla (aprobada, pagada y con la estadía iniciada). */
  canComplete?: boolean;
}

export interface BookingRequest {
  roomId: number;
  startDate: string;
  /** Duración del alquiler en meses (1–12). El backend calcula la fecha de fin. */
  months: number;
  notes?: string;
}

export interface Review {
  id: number;
  roomId: number;
  authorName: string;
  rating: number;
  comment: string;
  createdAt?: string;
}

export interface ReviewRequest {
  bookingId: number;
  rating: number;
  comment: string;
}

export interface ApiResponse<T> {
  success: boolean;
  message: string;
  data: T;
  timestamp?: string;
}

export interface PageResponse<T> {
  content: T[];
  pageNumber: number;
  pageSize: number;
  totalElements: number;
  totalPages: number;
  last: boolean;
}

// ==========================================
// ACCESO CON GOOGLE (POST /auth/google)
// ==========================================
export interface GoogleConfig {
  enabled: boolean;
  clientId: string | null;
}

/** Si roleRequired es true, falta elegir inquilino o propietario (primera vez). */
export interface GoogleLoginResponse {
  roleRequired: boolean;
  session: AuthResponse | null;
  profile: { email: string; firstName: string; lastName: string; picture: string | null } | null;
}

// ==========================================
// MERCADO PAGO INTEGRATION MODELS
// ==========================================
export type MercadoPagoSubMethod = 'YAPE' | 'PLIN' | 'CREDIT_CARD' | 'DEBIT_CARD';

export type PaymentStatus = 'PENDING' | 'COMPLETED' | 'FAILED' | 'REFUNDED';
export type PaymentPurpose = 'BOOKING' | 'ROOM_PUBLICATION';

/** Checkout Pro creado por el backend: el frontend redirige a checkoutUrl. */
export interface CheckoutSession {
  paymentId: number;
  purpose: PaymentPurpose;
  preferenceId: string;
  checkoutUrl: string;
  amount: number;
  currency: string;
}

/** Estado de un pago conciliado por el backend con Mercado Pago. */
export interface PaymentStatusResult {
  paymentId: number;
  purpose: PaymentPurpose;
  reservationId?: number;
  roomId: number;
  concept: string;
  status: PaymentStatus;
  statusDetail?: string;
  amount: number;
  currency: string;
  paymentMethod: string;
  /** Número de operación en Mercado Pago. */
  providerPaymentId?: string;
  paidAt?: string;
}

/** Lo que pagará el usuario por su próxima publicación (GET /payments/publication-fee). */
export interface PublicationFeeQuote {
  publicationFee: number;
  firstPublicationFree: boolean;
  nextPublicationFree: boolean;
  nextPublicationAmount: number;
}

/** Tarifa de publicación que configura el administrador (GET/PUT /admin/payments/publication-fee). */
export interface PublicationFeeSettings {
  /** Precio por publicación en soles; 0 = publicar es gratis para todos. */
  publicationFee: number;
  firstPublicationFree: boolean;
  /** Solo se aprueban publicaciones con la tarifa pagada (apagado mientras RoomiGo está en pruebas). */
  approveRequiresPayment: boolean;
  /** Monto mínimo que se puede cobrar por Mercado Pago (entre 0 y este valor no se acepta). */
  minimumCharge: number;
  /** Publicaciones que todavía deben la tarifa. */
  unpaidPublications: number;
  updatedAt?: string;
  updatedBy?: string;
}

/** Room.paymentMethod de las publicaciones que no pagaron tarifa. */
export const FREE_PUBLICATION_METHODS: Record<string, string> = {
  PRIMERA_GRATIS: 'Primera publicación gratis',
  SIN_COSTO: 'Publicación sin costo'
};

/** Estado de la pasarela de pagos para el administrador (GET /admin/payments/gateway). Sin credenciales. */
export interface PaymentGatewayStatus {
  configured: boolean;
  /** true: cuenta de prueba; false: cuenta real; null: Mercado Pago no respondió. */
  testAccount: boolean | null;
  accountNickname?: string;
  siteId?: string;
  returnUrl?: string;
  autoReturnEnabled: boolean;
  webhookUrl?: string;
  webhookEnabled: boolean;
  webhookSecretConfigured: boolean;
  paymentMethods: { id: string; name: string; type: string }[];
  completedCount: number;
  pendingCount: number;
  failedCount: number;
  refundedCount: number;
  totalCollected: number;
  /** Cobros hechos en Mercado Pago que RoomiGo no aplicó y hay que reembolsar. */
  needsRefund: PaymentStatusResult[];
}

/** Cobro de un concepto que RoomiGo no aplicó y había que devolver. */
export interface AdminPaymentRefund {
  providerPaymentId: string;
  amount: number;
  reason: string;
  chargedAt?: string;
  /** null mientras siga pendiente de devolución. */
  refundedAt?: string | null;
}

/** Cobro en el historial del administrador (GET /admin/payments/history). */
export interface AdminPayment {
  paymentId: number;
  purpose: PaymentPurpose;
  concept: string;
  /** null si la publicación se eliminó. */
  roomId?: number | null;
  reservationId?: number | null;
  /** Inquilino (reserva) o propietario (publicación); null si la publicación se eliminó. */
  payerName?: string | null;
  payerEmail?: string | null;
  amount: number;
  currency: string;
  status: PaymentStatus;
  statusDetail?: string | null;
  paymentMethod: string;
  providerPaymentId?: string | null;
  paidAt?: string | null;
  createdAt: string;
  refunds: AdminPaymentRefund[];
}

/** Nombres legibles de los medios de pago de Mercado Pago Perú. */
const PAYMENT_METHOD_LABELS: Record<string, string> = {
  yape: 'Yape',
  visa: 'Visa',
  master: 'Mastercard',
  amex: 'American Express',
  diners: 'Diners Club',
  debvisa: 'Visa Débito',
  debmaster: 'Mastercard Débito',
  pagoefectivo_atm: 'PagoEfectivo',
  paycash: 'PayCash',
  account_money: 'Saldo de Mercado Pago',
  MERCADO_PAGO: 'Mercado Pago'
};

export function paymentMethodLabel(method?: string | null): string {
  return (method && PAYMENT_METHOD_LABELS[method]) || method || 'Mercado Pago';
}

/** Por qué hay que devolver un cobro (payment_refunds.reason), en palabras del administrador. */
export const REFUND_REASON_LABELS: Record<string, string> = {
  reserva_no_vigente: 'Se pagó una reserva ya cancelada o rechazada',
  monto_no_coincide: 'Mercado Pago cobró un monto distinto al esperado',
  cobro_duplicado: 'Cobro adicional de algo que ya estaba pagado',
  publicacion_sin_costo: 'Se pagó una publicación que ya no tenía costo',
  publicacion_eliminada: 'Se pagó una publicación que ya se había eliminado'
};



export type NotificationType =
  | 'BOOKING_REQUEST' | 'BOOKING_APPROVED' | 'BOOKING_REJECTED' | 'BOOKING_CANCELLED' | 'BOOKING_COMPLETED'
  | 'PAYMENT_CONFIRMED' | 'PAYMENT_RECEIVED' | 'PUBLICATION_PAID'
  | 'ROOM_APPROVED' | 'ROOM_REJECTED' | 'REVIEW_RECEIVED'
  | 'VISIT_REQUESTED' | 'VISIT_CONFIRMED' | 'VISIT_DECLINED' | 'VISIT_CANCELLED';

/** Aviso para el usuario autenticado (reservas, pagos, publicaciones). */
export interface AppNotification {
  id: number;
  type: NotificationType;
  title: string;
  message: string;
  read: boolean;
  createdAt: string;
}

// ==========================================
// VISITAS (publicaciones en venta)
// ==========================================
export type VisitRequestStatus = 'PENDING' | 'CONFIRMED' | 'DECLINED' | 'CANCELLED';

export interface VisitRequestPayload {
  roomId: number;
  /** yyyy-MM-dd */
  preferredDate: string;
  /** HH:mm (opcional) */
  preferredTime?: string | null;
  contactPhone?: string;
  message?: string;
}

export interface VisitRequest {
  id: number;
  roomId: number;
  roomTitle: string;
  roomAddress?: string;
  roomMainImageUrl?: string;
  salePrice?: number;
  requesterName: string;
  requesterEmail: string;
  contactPhone?: string;
  ownerName: string;
  /** Solo llega al interesado cuando el propietario confirma. */
  ownerPhone?: string | null;
  preferredDate: string;
  preferredTime?: string | null;
  message?: string;
  status: VisitRequestStatus;
  ownerNote?: string;
  createdAt?: string;
}
