import { createSlice, type PayloadAction } from '@reduxjs/toolkit';
import type { Role, UserResponse } from '../../types/api';

interface AuthState { user: UserResponse | null; roles: Role[]; authenticated: boolean }
const initialState: AuthState = { user: null, roles: [], authenticated: Boolean(localStorage.getItem('shopsphere.accessToken')) };

const authSlice = createSlice({
  name: 'auth', initialState,
  reducers: {
    setIdentity(state, action: PayloadAction<{ user: UserResponse; roles: Role[] }>) { state.user = action.payload.user; state.roles = action.payload.roles; state.authenticated = true; },
    setRoles(state, action: PayloadAction<Role[]>) { state.roles = action.payload; state.authenticated = true; },
    clearIdentity(state) { state.user = null; state.roles = []; state.authenticated = false; },
  },
});
export const { setIdentity, setRoles, clearIdentity } = authSlice.actions;
export default authSlice.reducer;
