import axios from 'axios';
import type { InternalAxiosRequestConfig } from 'axios';

const base = (name: string, fallback: string): string => import.meta.env[name] || fallback;
let refreshInFlight: Promise<string> | undefined;

function createClient(envName: string, fallback: string, refreshable = false) {
  const client = axios.create({ baseURL: base(envName, fallback), headers: { 'Content-Type': 'application/json' } });
  client.interceptors.request.use((config: InternalAxiosRequestConfig) => {
    const token = localStorage.getItem('shopsphere.accessToken');
    if (token) config.headers.Authorization = `Bearer ${token}`;
    return config;
  });
  if (refreshable) {
    client.interceptors.response.use((response) => response, async (error: unknown) => {
      if (!axios.isAxiosError(error)) return Promise.reject(error);
      const request = error.config as (InternalAxiosRequestConfig & { _retried?: boolean }) | undefined;
      const refreshToken = localStorage.getItem('shopsphere.refreshToken');
      if (error.response?.status !== 401 || !request || request._retried || !refreshToken || request.url?.includes('/api/auth/')) return Promise.reject(error);
      request._retried = true;
      try {
        refreshInFlight ||= userClient.post('/api/auth/refresh', { refreshToken }).then(({ data }) => {
          localStorage.setItem('shopsphere.accessToken', data.accessToken as string);
          localStorage.setItem('shopsphere.refreshToken', data.refreshToken as string);
          return data.accessToken as string;
        }).finally(() => { refreshInFlight = undefined; });
        const accessToken = await refreshInFlight;
        request.headers.Authorization = `Bearer ${accessToken}`;
        return client(request);
      } catch (refreshError) {
        localStorage.removeItem('shopsphere.accessToken');
        localStorage.removeItem('shopsphere.refreshToken');
        window.dispatchEvent(new Event('shopsphere:session-expired'));
        return Promise.reject(refreshError);
      }
    });
  }
  return client;
}

export const userClient = createClient('VITE_USER_API_URL', '/user-api', true);
export const productClient = createClient('VITE_PRODUCT_API_URL', '/product-api', true);
export const orderClient = createClient('VITE_ORDER_API_URL', '/order-api', true);

export const googleAuthorizationUrl = `${import.meta.env.VITE_USER_API_URL_DIRECT || 'http://localhost:8081'}/oauth2/authorization/google`;
