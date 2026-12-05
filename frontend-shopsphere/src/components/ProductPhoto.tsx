import { useQuery } from '@tanstack/react-query';
import { productService } from '../services/productService';
import type { ProductResponse } from '../types/api';

interface ProductPhotoProps { product: ProductResponse; alt?: string; className?: string }
export function ProductPhoto({ product, alt = product.name, className = '' }: ProductPhotoProps) {
  const { data: src, error } = useQuery({
    queryKey: ['product-image', product.id],
    queryFn: async () => URL.createObjectURL(await productService.image(product.id)),
    retry: false,
    staleTime: Infinity,
    enabled: Boolean(product.imageKey),
  });
  return src ? <img className={className} src={src} alt={alt} /> : product.imageKey && error ? <span className="image-unavailable" role="img" aria-label={`Image unavailable for ${product.name}`}>Image unavailable</span> : null;
}
