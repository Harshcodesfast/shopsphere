import type { Role } from '../types/api';

export function rolesFromToken(): Role[] {
  try {
    const token=localStorage.getItem('shopsphere.accessToken');
    if(!token)return [];
    const payload=JSON.parse(atob(token.split('.')[1].replace(/-/g,'+').replace(/_/g,'/')));
    return Array.isArray(payload.roles)?payload.roles:[];
  } catch { return []; }
}
