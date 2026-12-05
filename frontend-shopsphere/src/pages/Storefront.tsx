import React, { useMemo, useRef, useState } from 'react';
import { ArrowDown, ArrowRight, CircleUserRound, Heart, LoaderCircle, Search, ShoppingBag, SlidersHorizontal, Sparkles, X } from 'lucide-react';
import { useQuery } from '@tanstack/react-query';
import axios from 'axios';
import { Link, useNavigate } from 'react-router-dom';
import { useAppDispatch, useAppSelector } from '../app/hooks';
import { addProduct, clearCart, setProductQuantity, replaceCart } from '../features/cart/cartSlice';
import { orderService } from '../services/orderService';
import { productService } from '../services/productService';
import type { ApiError, ProductResponse } from '../types/api';
import { ProductPhoto } from '../components/ProductPhoto';
import { motion } from 'framer-motion';

const money = (value: number) => new Intl.NumberFormat(undefined, { maximumFractionDigits: 2 }).format(Number(value || 0));
const readableError = (error: unknown, fallback: string) => {
  if (axios.isAxiosError<ApiError | string>(error)) {
    const data = error.response?.data;
    if (typeof data === 'string' && data) return data;
    if (data && typeof data === 'object') return data.message || Object.values(data.messages || {}).join(', ') || fallback;
  }
  return fallback;
};

export function Storefront() {
  const navigate = useNavigate();
  const dispatch = useAppDispatch();
  const items = useAppSelector((state) => state.cart);
  const user = useAppSelector((state) => state.auth.user);
  const roles = useAppSelector((state) => state.auth.roles);
  const [query, setQuery] = useState('');
  const [activeCategory, setActiveCategory] = useState('All finds');
  const [brandFilter, setBrandFilter] = useState('All brands');
  const [brandInput, setBrandInput] = useState('');
  const [availableOnly, setAvailableOnly] = useState(false);
  const [sort, setSort] = useState('id,asc');
  const [page, setPage] = useState(0);
  const [cartOpen, setCartOpen] = useState(false);
  const [busy, setBusy] = useState(false);
  const [notice, setNotice] = useState('');
  const idempotency = useRef<{ fingerprint: string; key: string } | null>(null);

  const { data: catalogue, isPending: loading, error: productsError } = useQuery({
    queryKey: ['products', 'catalog', page, query, brandFilter, availableOnly, sort, activeCategory],
    queryFn: async () => {
      let rows: ProductResponse[];
      let totalPages = 1;
      if (query.trim()) rows = await productService.search(query.trim());
      else if (brandFilter !== 'All brands') rows = await productService.byBrand(brandFilter);
      else if (availableOnly) rows = await productService.available();
      else if (activeCategory !== 'All finds') {
        const first = await productService.list(0, 100, sort);
        rows = [...first.content];
        for (let next = 1; next < first.totalPages; next += 1) rows.push(...(await productService.list(next, 100, sort)).content);
      } else {
        const result = await productService.list(page, 12, sort);
        return { products: result.content, totalPages: result.totalPages };
      }
      if (activeCategory !== 'All finds') rows = rows.filter((product) => product.categoryName === activeCategory);
      if (availableOnly) rows = rows.filter((product) => product.available);
      if (activeCategory !== 'All finds' && rows.length > 12) {
        totalPages = Math.ceil(rows.length / 12);
        rows = rows.slice(page * 12, page * 12 + 12);
      }
      return { products: rows, totalPages };
    },
  });
  const categoryQuery = useQuery({ queryKey: ['categories'], queryFn: productService.categories });
  const allProducts = catalogue?.products ?? [];
  const totalPages = catalogue?.totalPages ?? 1;
  const error = productsError ? 'Could not load the catalogue. Sign in and check that Product Service is running on port 8082.' : categoryQuery.error ? 'Could not load product categories from Product Service.' : '';
  const categories = useMemo(() => ['All finds', ...(categoryQuery.data || []).map((category) => category.name)], [categoryQuery.data]);
  const shown = useMemo(() => allProducts.filter((p) => (!availableOnly || p.available) && (activeCategory === 'All finds' || p.categoryName === activeCategory)), [allProducts, availableOnly, activeCategory]);
  const count = items.reduce((n, row) => n + row.quantity, 0);
  const total = items.reduce((n, row) => n + Number(row.product.price) * row.quantity, 0);

  const add = (product: ProductResponse) => {
    const current = items.find((r) => r.product.id === product.id)?.quantity || 0;
    if (!product.available || product.stockQuantity < 1) { setNotice('This product is currently unavailable.'); return; }
    if (Number.isInteger(product.stockQuantity) && current >= product.stockQuantity) { setNotice(`Only ${product.stockQuantity} of this find are currently in stock.`); return; }
    dispatch(addProduct(product));
  };
  const setQuantity = (id: number, quantity: number) => {
    const row = items.find((r) => r.product.id === id);
    if (row && Number.isInteger(row.product.stockQuantity) && quantity > row.product.stockQuantity) { setNotice(`Only ${row.product.stockQuantity} of this find are currently in stock.`); return; }
    dispatch(setProductQuantity({ id, quantity }));
  };

  const checkout = async () => {
    if (!user) { navigate('/login'); return; }
    setBusy(true); setNotice('');
    try {
      const fingerprint = JSON.stringify(items.map(({ product, quantity }) => ({ productId: product.id, quantity })).sort((a, b) => a.productId - b.productId));
      if (!idempotency.current || idempotency.current.fingerprint !== fingerprint) idempotency.current = { fingerprint, key: crypto.randomUUID() };
      const latestProducts = await Promise.all(items.map(({ product }) => productService.get(product.id)));
      const refreshed = items.map((item, index) => ({ product: latestProducts[index], quantity: item.quantity }));
      dispatch(replaceCart(refreshed));
      const unavailable = refreshed.find(({ product, quantity }) => !product.available || product.stockQuantity < quantity);
      if (unavailable) { setNotice(`${unavailable.product.name} no longer has enough stock. Your cart was updated; review the quantities and try again.`); return; }
      const result = await orderService.create(items.map(({ product, quantity }) => ({ productId: product.id, quantity })), idempotency.current.key);
      idempotency.current = null;
      dispatch(clearCart()); setCartOpen(false); setNotice(`Order #${result.id} placed. Thanks for shopping with us.`);
    } catch (e: unknown) {
      const status = axios.isAxiosError(e) ? e.response?.status : undefined;
      setNotice(status === 403 ? 'The current backend restricts order creation to ROLE_ADMIN. Your cart is saved; an administrator role or backend permission change is needed for customer checkout.' : readableError(e, 'We could not place that order. Your cart is saved.'));
    } finally { setBusy(false); }
  };

  return <motion.div className="storefront-shell" initial={{ opacity: 0 }} animate={{ opacity: 1 }} transition={{ duration: 0.25 }}>
    <div className="announcement">Thoughtful finds for the everyday <span>✳</span></div>
    <header className="topbar"><Link className="brand" to="/" aria-label="ShopSphere home"><span className="brand-mark">s</span>shopsphere<span className="brand-dot">.</span></Link><nav><Link to="/products">Shop all</Link><a href="/#story">Our story</a>{user && <Link to="/orders">My orders</Link>}{roles.includes('ROLE_ADMIN') && <Link to="/admin">Admin</Link>}</nav><div className="header-actions"><Link className="icon-btn account-btn" to="/account" aria-label={user ? 'Account' : 'Sign in'}><CircleUserRound size={19}/><span>{user ? user.firstName || 'Account' : 'Sign in'}</span></Link><button className="bag-btn" onClick={() => setCartOpen(true)}><ShoppingBag size={18}/><span>Bag</span><b>{count}</b></button></div></header>
    <main id="top"><section className="hero"><div className="hero-copy"><div className="eyebrow"><span className="eyebrow-line"/> MADE FOR THE EVERYDAY <span className="eyebrow-line"/></div><h1>Find your<br/><em>little</em> something.</h1><p>Thoughtful things for the home, the everyday, and all the lovely in between.</p><a className="dark-button" href="#shop">Find your thing <ArrowRight size={16}/></a><div className="hero-foot"><span>01 — A considered collection</span><span>Independent finds, always <Sparkles size={14}/></span></div></div><div className="hero-art"><div className="art-orbit orbit-one"/><div className="art-orbit orbit-two"/><div className="art-sun"/><div className="hero-blob"><span className="blob-word">GOOD<br/>THINGS<br/><i>grow here</i></span></div><div className="hero-flower flower-a">✳</div><div className="hero-flower flower-b">✿</div><div className="hero-note">THE SOFT<br/>SIDE OF<br/>SHOPPING <ArrowDown size={14}/></div><div className="hero-stamp">EST. WITH<br/>CARE <span>✳</span></div></div></section>
      <div className="ticker"><div>GOOD THINGS, GOOD DAYS <span>✳</span> MADE TO BE KEPT <span>✳</span> FIND A LITTLE JOY <span>✳</span> GOOD THINGS, GOOD DAYS <span>✳</span> MADE TO BE KEPT <span>✳</span> FIND A LITTLE JOY <span>✳</span></div></div>
      <section className="shop-section" id="shop"><div className="section-intro"><div><div className="eyebrow muted">THE SHOP <span className="tiny-spark">✳</span></div><h2>A few of our <em>favourites.</em></h2><p>Useful, beautiful, and just a bit unexpected.</p></div><div className="product-count">{loading ? 'Gathering good things…' : `${shown.length} lovely ${shown.length === 1 ? 'find' : 'finds'}`} <ArrowDown size={16}/></div></div>
        <div className="shop-controls"><div className="filters">{categories.map((category) => <button key={category} onClick={() => {setActiveCategory(category);setPage(0);}} className={activeCategory === category ? 'filter active' : 'filter'}>{category}</button>)}</div><div className="catalog-filters"><label className="search"><Search size={17}/><input value={query} onChange={(e) => {setQuery(e.target.value);setPage(0);}} placeholder="Search product names…"/><SlidersHorizontal size={16}/></label><label className="brand-filter">Brand<input value={brandInput} onChange={(e) => setBrandInput(e.target.value)} onKeyDown={(e) => {if(e.key==='Enter'){e.preventDefault();setBrandFilter(brandInput.trim()||'All brands');setPage(0);}}} placeholder="Type brand, press Enter"/></label><label className="available-filter"><input type="checkbox" checked={availableOnly} onChange={(e) => {setAvailableOnly(e.target.checked);setPage(0);}}/> Available</label>{!query && brandFilter === 'All brands' && !availableOnly && activeCategory === 'All finds' && <label className="sort-filter">Sort<select value={sort} onChange={(e)=>{setSort(e.target.value);setPage(0);}}><option value="id,asc">Default</option><option value="price,asc">Price: low to high</option><option value="price,desc">Price: high to low</option><option value="name,asc">Name: A to Z</option></select></label>}</div></div>
        {brandFilter !== 'All brands' && <button className="filter active" onClick={() => {setBrandFilter('All brands');setBrandInput('');}}>Brand: {brandFilter} ×</button>}
        {error && <div className="empty-state"><span>✳</span><p>{error}</p></div>}
        {loading && <><div className="loading"><LoaderCircle className="spin"/> Finding the good stuff…</div><div className="product-grid skeleton-grid" aria-hidden="true">{Array.from({length:8},(_,index)=><div className="skeleton-card" key={index}><div/><span/><i/></div>)}</div></>}
        {!loading && !error && shown.length === 0 && <div className="empty-state"><span>✳</span><p>No finds here just yet. Try another search.</p></div>}
        <div className="product-grid">{shown.map((product, index) => <article className="product-card" key={product.id} style={{'--delay': `${index * 50}ms`} as React.CSSProperties}><button className="product-image" onClick={() => navigate(`/product/${product.id}`)} aria-label={`View ${product.name}`}><div className={`image-placeholder tone-${index % 5}`} style={{display:'grid'}}><span>{(product.name || 'S').slice(0,1)}</span><small>{product.categoryName || 'A GOOD FIND'}</small></div><ProductPhoto product={product} alt={product.name}/><span className="quick-view">A closer look <ArrowRight size={14}/></span></button><div className="product-info"><div><div className="product-brand">{product.brand}</div><h3>{product.name}</h3></div><button className="heart-btn" onClick={() => add(product)} aria-label={`Add ${product.name} to bag`}><Heart size={17}/></button><div className="product-bottom"><span>{money(product.price)}</span><button disabled={!product.available||product.stockQuantity<1} onClick={() => add(product)}>Add to bag <span>+</span></button></div></div></article>)}</div>
        {totalPages > 1 && (activeCategory !== 'All finds' || (!query && brandFilter === 'All brands' && !availableOnly)) && <div className="pagination"><button disabled={page===0} onClick={() => setPage(Math.max(0,page-1))}>Previous</button><span>Page {page+1} of {totalPages}</span><button disabled={page+1>=totalPages} onClick={() => setPage(Math.min(totalPages-1,page+1))}>Next</button></div>}
      </section>
      <section className="story" id="story"><div className="story-art"><span className="story-sun"/><div className="story-vase"><div className="vase-neck"/><div className="vase-body"/></div><span className="story-stem stem-one">✿</span><span className="story-stem stem-two">✳</span><span className="story-star">✦</span></div><div className="story-copy"><div className="eyebrow muted">A NOTE FROM US <span className="tiny-spark">✳</span></div><h2>Less scrolling.<br/><em>More keeping.</em></h2><p>We believe the best things aren't always the loudest. They're the mug you reach for each morning, the candle that makes Tuesday feel special, the little details that make a place yours.</p><a href="#shop" className="text-link">Get to know your next favourite <ArrowRight size={15}/></a><span className="signature">With care, <i>the ShopSphere team</i></span></div></section>
      <section className="newsletter"><div><div className="eyebrow">GOOD THINGS ARE WAITING</div><h2>Find a little<br/>something <em>lovely.</em></h2><p>Explore the current ShopSphere catalogue and discover the things that make a day feel special.</p><Link className="dark-button" to="/products">Explore the shop <ArrowRight size={16}/></Link></div><span className="newsletter-star">✳</span></section>
    </main><footer><a className="brand" href="#top"><span className="brand-mark">s</span>shopsphere<span className="brand-dot">.</span></a><span>Thoughtful finds for the everyday.</span><div><a href="#shop">Shop</a><a href="#story">Our story</a><span>© ShopSphere 2026</span></div></footer>

    {notice && <div className="toast" role="status">{notice}<button onClick={() => setNotice('')} aria-label="Dismiss"><X size={16}/></button></div>}
    {cartOpen && <div className="scrim" onMouseDown={(e) => e.target === e.currentTarget && setCartOpen(false)}><aside className="drawer"><div className="drawer-head"><div><div className="eyebrow muted">YOUR LITTLE COLLECTION</div><h2>The bag <em>({count})</em></h2></div><button className="close-btn" onClick={() => setCartOpen(false)}><X/></button></div>{items.length === 0 ? <div className="cart-empty"><span>✳</span><h3>Room for a good find.</h3><p>Your bag is waiting for something lovely.</p><button className="dark-button" onClick={() => setCartOpen(false)}>Keep browsing <ArrowRight size={16}/></button></div> : <><div className="cart-lines">{items.map(({ product, quantity }) => <div className="cart-line" key={product.id}><div className="cart-thumb"><ProductPhoto product={product} alt="" className="cart-product-photo"/><span>{product.name?.[0]}</span></div><div className="cart-desc"><span>{product.brand}</span><h3>{product.name}</h3><div className="quantity"><button onClick={() => setQuantity(product.id, quantity - 1)}>−</button><span>{quantity}</span><button onClick={() => setQuantity(product.id, quantity + 1)}>+</button></div></div><b>{money(product.price * quantity)}</b></div>)}</div><div className="cart-summary"><div><span>Subtotal</span><b>{money(total)}</b></div><small>Shipping and taxes are figured out at checkout.</small><button className="dark-button checkout" onClick={checkout} disabled={busy}>{busy ? <LoaderCircle className="spin"/> : <>Continue to checkout <ArrowRight size={16}/></>}</button><button className="continue" onClick={() => setCartOpen(false)}>Keep looking around</button></div></>}</aside></div>}
  </motion.div>;
}
