export type Role = 'ROLE_USER' | 'ROLE_SUPPORT' | 'ROLE_ADMIN' | string;

export interface UserResponse {
  id: number;
  firstName: string;
  lastName: string;
  email: string;
  phone: string | null;
}

export interface AuthResponse {
  accessToken: string;
  refreshToken: string;
  tokenType: string;
  userId: number;
  email: string;
}

export interface ProductResponse {
  id: number;
  name: string;
  brand: string;
  description: string | null;
  price: number;
  stockQuantity: number;
  available: boolean;
  imageKey: string | null;
  categoryId: number;
  categoryName: string;
}

export interface ProductRequest {
  name: string;
  brand: string;
  description: string | null;
  price: number;
  stockQuantity: number;
  available: boolean;
  categoryId: number;
}

export interface CategoryResponse {
  id: number;
  name: string;
  description: string | null;
}

export interface CategoryRequest {
  name: string;
  description: string | null;
}

export interface PageResponse<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  number: number;
  size: number;
  first: boolean;
  last: boolean;
}

export interface OrderItemRequest {
  productId: number;
  quantity: number;
}

export interface OrderItemResponse {
  productId: number;
  productName: string;
  unitPrice: number;
  quantity: number;
  subtotal: number;
}

export type OrderStatus = 'PLACED' | 'CONFIRMED' | 'PROCESSING' | 'SHIPPED' | 'DELIVERED' | 'CANCELLED';

export interface OrderResponse {
  id: number;
  totalAmount: number;
  status: OrderStatus;
  createdAt: string;
  items: OrderItemResponse[];
}

export interface OrderStatusHistoryResponse {
  id: number;
  previousStatus: OrderStatus | null;
  newStatus: OrderStatus;
  changedBy: number;
  changedAt: string;
}

export interface ApiError {
  timestamp?: string;
  status?: number;
  error?: string;
  message?: string;
  messages?: Record<string, string>;
  path?: string;
}

export interface CartItem {
  product: ProductResponse;
  quantity: number;
}
