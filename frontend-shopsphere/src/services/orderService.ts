import type { OrderResponse, OrderStatus, OrderStatusHistoryResponse, PageResponse } from '../types/api';
import { orderClient } from './apiClients';

export const orderService = {
  create: async (items: { productId: number; quantity: number }[], idempotencyKey: string) => (await orderClient.post<OrderResponse>('/api/orders', { items }, { headers: { 'Idempotency-Key': idempotencyKey } })).data,
  mine: async (page = 0, size = 10) => (await orderClient.get<PageResponse<OrderResponse>>('/api/orders', { params: { page, size, sort: 'createdAt,desc' } })).data,
  get: async (id: number) => (await orderClient.get<OrderResponse>(`/api/orders/${id}`)).data,
  cancel: (id: number) => orderClient.patch<void>(`/api/orders/${id}/cancel`),
  history: async (id: number) => (await orderClient.get<OrderStatusHistoryResponse[]>(`/api/orders/${id}/history`)).data,
  adminList: async (page = 0, size = 20) => (await orderClient.get<PageResponse<OrderResponse>>('/api/orders/admin', { params: { page, size, sort: 'createdAt,desc' } })).data,
  adminSetStatus: (id: number, status: OrderStatus) => orderClient.patch<void>(`/api/orders/${id}/status`, { status }),
  adminHistory: async (id: number) => (await orderClient.get<OrderStatusHistoryResponse[]>(`/api/orders/admin/${id}/history`)).data,
};
