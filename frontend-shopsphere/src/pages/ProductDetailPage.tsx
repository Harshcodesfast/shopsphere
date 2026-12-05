import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { ArrowLeft, ArrowRight, LoaderCircle } from 'lucide-react';
import { Link, useParams } from 'react-router-dom';
import { useAppDispatch } from '../app/hooks';
import { addProduct, setProductQuantity } from '../features/cart/cartSlice';
import { useAppSelector } from '../app/hooks';
import { ProductPhoto } from '../components/ProductPhoto';
import { productService } from '../services/productService';

export default function ProductDetailPage(){
 const {id}=useParams();const productId=Number(id);const dispatch=useAppDispatch();const cart=useAppSelector((s)=>s.cart);const [quantity,setQuantity]=useState(1);const [added,setAdded]=useState(false);
 const query=useQuery({queryKey:['product',productId],queryFn:()=>productService.get(productId),enabled:Number.isInteger(productId)&&productId>0});
 if(query.isPending)return <main className="detail-route"><LoaderCircle className="spin"/> Loading product…</main>;
 if(query.error||!query.data)return <main className="detail-route"><Link to="/products" className="admin-back"><ArrowLeft size={15}/> Back to catalogue</Link><div className="admin-error">Product details are unavailable. Check the catalogue service and your sign-in.</div></main>;
 const product=query.data;
 return <main className="detail-route"><Link to="/products" className="admin-back"><ArrowLeft size={15}/> Back to catalogue</Link><section className="detail-modal route-product"><div className="detail-image"><ProductPhoto product={product} alt={product.name} className="detail-product-photo"/><span>{product.name[0]}</span></div><div className="detail-copy"><div className="eyebrow muted">{product.brand} <span className="tiny-spark">✳</span></div><h1>{product.name}</h1><p>{product.description||'A thoughtful find for your everyday.'}</p><span className="detail-category">{product.categoryName}</span><p className="stock-copy">{product.available&&product.stockQuantity>0?`${product.stockQuantity} currently in stock`:'Currently unavailable'}</p><div className="detail-price">{new Intl.NumberFormat(undefined,{maximumFractionDigits:2}).format(product.price)}</div><div className="quantity"><button aria-label="Decrease quantity" onClick={()=>setQuantity(Math.max(1,quantity-1))}>−</button><span>{quantity}</span><button aria-label="Increase quantity" disabled={quantity>=product.stockQuantity||!product.available} onClick={()=>setQuantity(Math.min(product.stockQuantity,quantity+1))}>+</button></div><button className="dark-button" disabled={!product.available||product.stockQuantity<1} onClick={()=>{const current=cart.find((row)=>row.product.id===product.id)?.quantity||0;const finalQuantity=Math.min(product.stockQuantity,current+quantity);if(current)dispatch(setProductQuantity({id:product.id,quantity:finalQuantity}));else for(let i=0;i<finalQuantity;i++)dispatch(addProduct(product));setAdded(true);}}>Add to bag <ArrowRight size={16}/></button>{added&&<p className="auth-notice" role="status">Added to your bag.</p>}</div></section></main>;
}
