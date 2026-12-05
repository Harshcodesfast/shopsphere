import { configureStore } from '@reduxjs/toolkit';
import authReducer from '../features/auth/authSlice';
import cartReducer from '../features/cart/cartSlice';

export const store = configureStore({ reducer: { auth: authReducer, cart: cartReducer } });
store.subscribe(() => localStorage.setItem('shopsphere.cart', JSON.stringify(store.getState().cart)));
export type RootState = ReturnType<typeof store.getState>;
export type AppDispatch = typeof store.dispatch;
