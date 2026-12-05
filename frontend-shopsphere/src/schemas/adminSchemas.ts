import { z } from 'zod';

export const productSchema = z.object({
  name: z.string().trim().min(1, 'Product name is required'),
  brand: z.string().trim().min(1, 'Brand is required'),
  description: z.string(),
  price: z.number().min(0.01, 'Price must be at least 0.01'),
  stockQuantity: z.number().int().min(0, 'Stock cannot be negative'),
  available: z.boolean(),
  categoryId: z.number().int().positive('Choose a category'),
});
export const categorySchema = z.object({ name: z.string().trim().min(1).max(100), description: z.string() });
export type ProductFormValues = z.infer<typeof productSchema>;
export type CategoryFormValues = z.infer<typeof categorySchema>;
