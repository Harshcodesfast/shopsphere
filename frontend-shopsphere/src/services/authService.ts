import type { AuthResponse, UserResponse } from '../types/api';
import { userClient } from './apiClients';

export const authService = {
  login: async (body: { email: string; password: string }) => (await userClient.post<AuthResponse>('/api/auth/login', body)).data,
  register: async (body: { firstName: string; lastName: string; email: string; password: string; phone?: string }) => (await userClient.post<UserResponse>('/api/auth/register', body)).data,
  me: async () => (await userClient.get<UserResponse>('/api/users/me')).data,
  refresh: async (refreshToken: string) => (await userClient.post<AuthResponse>('/api/auth/refresh', { refreshToken })).data,
  logout: (refreshToken: string) => userClient.post<void>('/api/auth/logout', { refreshToken }),
  logoutAll: () => userClient.post<void>('/api/auth/logout-all'),
};
