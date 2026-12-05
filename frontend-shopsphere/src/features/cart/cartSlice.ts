import { createSlice, type PayloadAction } from '@reduxjs/toolkit';
import type { CartItem, ProductResponse } from '../../types/api';

function loadCart(): CartItem[] {
  try {
    const value: unknown = JSON.parse(localStorage.getItem('shopsphere.cart') || '[]');
    if (!Array.isArray(value)) return [];
    return value.filter((row): row is CartItem => typeof row === 'object' && row !== null && 'product' in row && 'quantity' in row && Number.isInteger(row.quantity) && row.quantity > 0);
  } catch { return []; }
}

const cartSlice = createSlice({
  name: 'cart', initialState: loadCart(),
  reducers: {
    addProduct(state, action: PayloadAction<ProductResponse>) {
      const existing = state.find((row) => row.product.id === action.payload.id);
      if (existing) existing.quantity += 1;
      else state.push({ product: action.payload, quantity: 1 });
    },
    setProductQuantity(state, action: PayloadAction<{ id: number; quantity: number }>) {
      const row = state.find((item) => item.product.id === action.payload.id);
      if (action.payload.quantity <= 0) return state.filter((item) => item.product.id !== action.payload.id);
      if (row) row.quantity = action.payload.quantity;
    },
    clearCart: () => [],
    replaceCart: (_state, action: PayloadAction<CartItem[]>) => action.payload,
  },
});
export const { addProduct, setProductQuantity, clearCart, replaceCart } = cartSlice.actions;
export default cartSlice.reducer;
