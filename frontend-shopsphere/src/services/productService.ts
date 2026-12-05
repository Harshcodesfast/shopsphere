import type { CategoryRequest, CategoryResponse, PageResponse, ProductRequest, ProductResponse } from '../types/api';
import { productClient } from './apiClients';

export const productService = {
  list: async (page: number, size: number, sort = 'id,asc') => (await productClient.get<PageResponse<ProductResponse>>('/api/products/paginated', { params: { page, size, sort } })).data,
  search: async (keyword: string) => (await productClient.get<ProductResponse[]>('/api/products/search', { params: { keyword } })).data,
  byBrand: async (brand: string) => (await productClient.get<ProductResponse[]>(`/api/products/brand/${encodeURIComponent(brand)}`)).data,
  available: async () => (await productClient.get<ProductResponse[]>('/api/products/available')).data,
  get: async (id: number) => (await productClient.get<ProductResponse>(`/api/products/${id}`)).data,
  image: async (id: number) => (await productClient.get<Blob>(`/api/products/${id}/image`, { responseType: 'blob' })).data,
  create: async (body: ProductRequest) => (await productClient.post<ProductResponse>('/api/products', body)).data,
  update: async (id: number, body: ProductRequest) => (await productClient.put<ProductResponse>(`/api/products/${id}`, body)).data,
  remove: (id: number) => productClient.delete<void>(`/api/products/${id}`),
  uploadImage: async (id: number, file: File) => {
    const form = new FormData();
    form.append('image', file);
    return (await productClient.post<ProductResponse>(`/api/products/${id}/image`, form, { headers: { 'Content-Type': 'multipart/form-data' } })).data;
  },
  removeImage: (id: number) => productClient.delete<void>(`/api/products/${id}/image`),
  categories: async () => (await productClient.get<CategoryResponse[]>('/api/categories')).data,
  createCategory: async (body: CategoryRequest) => (await productClient.post<CategoryResponse>('/api/categories', body)).data,
  updateCategory: async (id: number, body: CategoryRequest) => (await productClient.put<CategoryResponse>(`/api/categories/${id}`, body)).data,
  removeCategory: (id: number) => productClient.delete<void>(`/api/categories/${id}`),
  lowStock: async (threshold = 5) => (await productClient.get<ProductResponse[]>('/api/products/inventory/low-stock', { params: { threshold } })).data,
  outOfStock: async () => (await productClient.get<ProductResponse[]>('/api/products/inventory/out-of-stock')).data,
};
