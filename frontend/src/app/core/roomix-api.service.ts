import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import {
  ApiResponse, PageResponse, Room, RoomFilter, RoomRequest, Property, PropertyRequest,
  Booking, BookingRequest, Review, ReviewRequest, AdminStats, VisitRequest,
  VisitRequestPayload, VisitRequestStatus, User, PaymentGatewayStatus, AdminPayment, PublicationFeeQuote, PublicationFeeSettings,
  AdminAction, AdminReview
} from './models';
import { AuthService } from './auth.service';
import { getApiBaseUrl } from './api-config';

@Injectable({ providedIn: 'root' })
export class RoomixApiService {
  private get baseUrl(): string { return getApiBaseUrl(); }

  constructor(private http: HttpClient, private auth: AuthService) {}

  searchRooms(filter?: RoomFilter, page = 0, size = 50, sortBy = 'id', sortDir = 'DESC'):
    Observable<ApiResponse<PageResponse<Room>>> {
    let params = new HttpParams().set('page', page).set('size', size).set('sortBy', sortBy).set('sortDir', sortDir);
    if (filter) {
      if (filter.city) params = params.set('city', filter.city);
      if (filter.district) params = params.set('district', filter.district);
      if (filter.minPrice != null) params = params.set('minPrice', filter.minPrice);
      if (filter.maxPrice != null) params = params.set('maxPrice', filter.maxPrice);
      if (filter.operation) params = params.set('operation', filter.operation);
      if (filter.roomType) params = params.set('roomType', filter.roomType);
      if (filter.minBedrooms != null) params = params.set('minBedrooms', filter.minBedrooms);
      if (filter.privateBathroom != null) params = params.set('privateBathroom', filter.privateBathroom);
      if (filter.offersWifi != null) params = params.set('offersWifi', filter.offersWifi);
      if (filter.acceptsPets != null) params = params.set('acceptsPets', filter.acceptsPets);
      if (filter.minRating != null) params = params.set('minRating', filter.minRating);
    }
    return this.http.get<ApiResponse<PageResponse<Room>>>(`${this.baseUrl}/rooms/search`, { params });
  }

  getRoomById(id: number) { return this.http.get<ApiResponse<Room>>(`${this.baseUrl}/rooms/${id}`); }
  /** Detalle en cualquier estado (oculta o en revisión), solo para su propietario o el administrador. Sin caché de CDN. */
  getRoomForManagement(id: number) {
    return this.http.get<ApiResponse<Room>>(`${this.baseUrl}/rooms/${id}/manage`, { headers: this.auth.getAuthHeaders() });
  }
  createRoom(request: RoomRequest) { return this.http.post<ApiResponse<Room>>(`${this.baseUrl}/rooms`, request, { headers: this.auth.getAuthHeaders() }); }
  updateRoomStatus(id: number, status: string) {
    return this.http.patch<ApiResponse<Room>>(`${this.baseUrl}/rooms/${id}/status`, null,
      { headers: this.auth.getAuthHeaders(), params: new HttpParams().set('status', status) });
  }

  getMyProperties() { return this.http.get<ApiResponse<Property[]>>(`${this.baseUrl}/properties/my-properties`, { headers: this.auth.getAuthHeaders() }); }
  /** Solo para direcciones sin publicaciones: el backend responde 409 si aún tiene alguna. */
  deleteProperty(id: number) { return this.http.delete<ApiResponse<void>>(`${this.baseUrl}/properties/${id}`, { headers: this.auth.getAuthHeaders() }); }
  getMyRooms() { return this.http.get<ApiResponse<Room[]>>(`${this.baseUrl}/rooms/my-rooms`, { headers: this.auth.getAuthHeaders() }); }
  createProperty(request: PropertyRequest) { return this.http.post<ApiResponse<Property>>(`${this.baseUrl}/properties`, request, { headers: this.auth.getAuthHeaders() }); }

  createBooking(request: BookingRequest) { return this.http.post<ApiResponse<Booking>>(`${this.baseUrl}/bookings`, request, { headers: this.auth.getAuthHeaders() }); }
  getTenantBookings() { return this.http.get<ApiResponse<Booking[]>>(`${this.baseUrl}/bookings/my-bookings`, { headers: this.auth.getAuthHeaders() }); }
  getOwnerBookings() { return this.http.get<ApiResponse<Booking[]>>(`${this.baseUrl}/bookings/owner-requests`, { headers: this.auth.getAuthHeaders() }); }
  updateBookingStatus(bookingId: number, status: string) {
    return this.http.patch<ApiResponse<Booking>>(`${this.baseUrl}/bookings/${bookingId}/status`, null,
      { headers: this.auth.getAuthHeaders(), params: new HttpParams().set('status', status) });
  }

  getReviewsByRoom(roomId: number) { return this.http.get<ApiResponse<Review[]>>(`${this.baseUrl}/reviews/room/${roomId}`); }
  createReview(request: ReviewRequest) { return this.http.post<ApiResponse<Review>>(`${this.baseUrl}/reviews`, request, { headers: this.auth.getAuthHeaders() }); }

  getPendingRooms() { return this.http.get<ApiResponse<Room[]>>(`${this.baseUrl}/admin/rooms/pending`, { headers: this.auth.getAuthHeaders() }); }
  getAllRoomsAdmin() { return this.http.get<ApiResponse<Room[]>>(`${this.baseUrl}/admin/rooms`, { headers: this.auth.getAuthHeaders() }); }
  getPaymentGateway() {
    return this.http.get<ApiResponse<PaymentGatewayStatus>>(`${this.baseUrl}/admin/payments/gateway`, { headers: this.auth.getAuthHeaders() });
  }
  /** Historial de cobros (solo base de datos, no consulta a Mercado Pago). */
  getPaymentHistoryAdmin(limit = 300) {
    return this.http.get<ApiResponse<AdminPayment[]>>(`${this.baseUrl}/admin/payments/history`, { headers: this.auth.getAuthHeaders(), params: { limit } });
  }
  /** El cobro ya se devolvió desde Mercado Pago y su aviso no llegó. */
  markRefundReturnedAdmin(providerPaymentId: string) {
    return this.http.post<ApiResponse<null>>(`${this.baseUrl}/admin/payments/refunds/${encodeURIComponent(providerPaymentId)}/returned`, null, { headers: this.auth.getAuthHeaders() });
  }
  getPublicationFeeSettings() {
    return this.http.get<ApiResponse<PublicationFeeSettings>>(`${this.baseUrl}/admin/payments/publication-fee`, { headers: this.auth.getAuthHeaders() });
  }
  updatePublicationFeeSettings(request: { publicationFee: number; firstPublicationFree: boolean; approveRequiresPayment: boolean }) {
    return this.http.put<ApiResponse<PublicationFeeSettings>>(`${this.baseUrl}/admin/payments/publication-fee`, request, { headers: this.auth.getAuthHeaders() });
  }
  /** Cuánto pagará el usuario por su próxima publicación (gratis si es la primera de su cuenta). */
  getPublicationFeeQuote() {
    return this.http.get<ApiResponse<PublicationFeeQuote>>(`${this.baseUrl}/payments/publication-fee`, { headers: this.auth.getAuthHeaders() });
  }
  approveRoom(id: number) { return this.http.patch<ApiResponse<Room>>(`${this.baseUrl}/admin/rooms/${id}/approve`, null, { headers: this.auth.getAuthHeaders() }); }
  rejectRoom(id: number, reason?: string) {
    let params = new HttpParams();
    if (reason) params = params.set('reason', reason);
    return this.http.patch<ApiResponse<Room>>(`${this.baseUrl}/admin/rooms/${id}/reject`, null, { headers: this.auth.getAuthHeaders(), params });
  }
  getAdminStats() { return this.http.get<ApiResponse<AdminStats>>(`${this.baseUrl}/admin/stats`, { headers: this.auth.getAuthHeaders() }); }
  getAdminUsers() { return this.http.get<ApiResponse<User[]>>(`${this.baseUrl}/admin/users`, { headers: this.auth.getAuthHeaders() }); }
  /** Suspender (cierra sus sesiones y oculta sus publicaciones) o reactivar una cuenta. */
  setUserStatusAdmin(id: number, status: 'ACTIVE' | 'SUSPENDED', reason?: string) {
    return this.http.patch<ApiResponse<User>>(`${this.baseUrl}/admin/users/${id}/status`, { status, reason: reason || null },
      { headers: this.auth.getAuthHeaders() });
  }
  setUserRoleAdmin(id: number, role: 'ROLE_TENANT' | 'ROLE_OWNER') {
    return this.http.patch<ApiResponse<User>>(`${this.baseUrl}/admin/users/${id}/role`, { role }, { headers: this.auth.getAuthHeaders() });
  }
  getUserRoomsAdmin(id: number) {
    return this.http.get<ApiResponse<Room[]>>(`${this.baseUrl}/admin/users/${id}/rooms`, { headers: this.auth.getAuthHeaders() });
  }
  getAdminReviews() {
    return this.http.get<ApiResponse<AdminReview[]>>(`${this.baseUrl}/admin/reviews`, { headers: this.auth.getAuthHeaders() });
  }
  /** Retira una opinión: deja de verse y de contar en el promedio (queda en Actividad). */
  removeReviewAdmin(id: number, reason?: string) {
    const params = reason ? new HttpParams().set('reason', reason) : undefined;
    return this.http.delete<ApiResponse<AdminReview>>(`${this.baseUrl}/admin/reviews/${id}`, { headers: this.auth.getAuthHeaders(), params });
  }
  getAdminActivity(limit = 200) {
    return this.http.get<ApiResponse<AdminAction[]>>(`${this.baseUrl}/admin/activity`,
      { headers: this.auth.getAuthHeaders(), params: new HttpParams().set('limit', limit) });
  }
  updateRoomLocation(id: number, locationData: { address: string; district: string; city?: string; latitude?: string; longitude?: string }) {
    return this.http.patch<ApiResponse<Room>>(`${this.baseUrl}/admin/rooms/${id}/location`, locationData, { headers: this.auth.getAuthHeaders() });
  }
  updateRoom(id: number, data: Partial<RoomRequest>) { return this.http.put<ApiResponse<Room>>(`${this.baseUrl}/rooms/${id}`, data, { headers: this.auth.getAuthHeaders() }); }
  deleteRoom(id: number) { return this.http.delete<ApiResponse<void>>(`${this.baseUrl}/rooms/${id}`, { headers: this.auth.getAuthHeaders() }); }
  updateRoomAdmin(id: number, data: Partial<RoomRequest>) { return this.http.put<ApiResponse<Room>>(`${this.baseUrl}/admin/rooms/${id}`, data, { headers: this.auth.getAuthHeaders() }); }
  deleteRoomAdmin(id: number) { return this.http.delete<ApiResponse<void>>(`${this.baseUrl}/admin/rooms/${id}`, { headers: this.auth.getAuthHeaders() }); }

  createVisitRequest(payload: VisitRequestPayload) { return this.http.post<ApiResponse<VisitRequest>>(`${this.baseUrl}/visit-requests`, payload, { headers: this.auth.getAuthHeaders() }); }
  getMyVisitRequests() { return this.http.get<ApiResponse<VisitRequest[]>>(`${this.baseUrl}/visit-requests/mine`, { headers: this.auth.getAuthHeaders() }); }
  getOwnerVisitRequests() { return this.http.get<ApiResponse<VisitRequest[]>>(`${this.baseUrl}/visit-requests/owner`, { headers: this.auth.getAuthHeaders() }); }
  updateVisitRequestStatus(id: number, status: VisitRequestStatus, note?: string) {
    return this.http.patch<ApiResponse<VisitRequest>>(`${this.baseUrl}/visit-requests/${id}/status`,
      { status, note: note?.trim() || null }, { headers: this.auth.getAuthHeaders() });
  }
}
