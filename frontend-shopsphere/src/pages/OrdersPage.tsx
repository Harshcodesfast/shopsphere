import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { ArrowLeft, ChevronDown, LoaderCircle } from 'lucide-react';
import { Link, Navigate } from 'react-router-dom';
import axios from 'axios';
import { useAppSelector } from '../app/hooks';
import { orderService } from '../services/orderService';
import type { ApiError, OrderResponse, OrderStatusHistoryResponse } from '../types/api';

function message(error: unknown) {
 if(axios.isAxiosError<ApiError|string>(error)){const body=error.response?.data;if(typeof body==='string')return body;if(body?.message)return body.message;}
 return 'The order request failed.';
}
const amount=(value:number)=>new Intl.NumberFormat(undefined,{maximumFractionDigits:2}).format(value);

export default function OrdersPage(){
 const user=useAppSelector((s)=>s.auth.user);const admin=useAppSelector((s)=>s.auth.roles.includes('ROLE_ADMIN'));const [open,setOpen]=useState<number|null>(null);
 const query=useQuery({queryKey:['orders',admin?'admin':'customer'],queryFn:async()=>admin?orderService.adminList().then(x=>x.content):orderService.mine().then(x=>x.content),enabled:Boolean(user)});
 const history=useQuery({queryKey:['order-history',open,admin],queryFn:()=>admin?orderService.adminHistory(open!):orderService.history(open!),enabled:Boolean(open)});
 if(!localStorage.getItem('shopsphere.accessToken'))return <Navigate to="/login" replace/>;
 const status=axios.isAxiosError(query.error)?query.error.response?.status:undefined;
 return <main className="orders-page"><Link to="/account" className="admin-back"><ArrowLeft size={15}/> Back to account</Link><div className="eyebrow muted">ORDER NOTES</div><h1>Your good <em>things.</em></h1><p className="account-lede">Order details and status history returned by the Order Service.</p>{!user?<div className="admin-error">Your profile has not loaded, so orders were not requested. <Link to="/account">Retry your account profile</Link>.</div>:!admin&&<div className="admin-error">The current backend applies ROLE_ADMIN to every order route, including customer order history. Your account is not authorized to view these orders.{status===403?' The server returned 403.':''}</div>}{!user?null:query.isPending?<div className="admin-loading"><LoaderCircle className="spin"/> Loading orders…</div>:query.error?<div className="admin-error">{message(query.error)}</div>:query.data?.length===0?<div className="admin-empty"><span>✳</span><p>No orders returned for this account.</p><Link to="/products" className="text-link">Find something lovely</Link></div>:<div className="order-list">{query.data?.map((order)=><OrderCard key={order.id} order={order} open={open===order.id} onToggle={()=>setOpen(open===order.id?null:order.id)} history={history.data} historyLoading={history.isPending} historyError={history.error?message(history.error):''}/>)}</div>}</main>;
}

function OrderCard({order,open,onToggle,history,historyLoading,historyError}:{order:OrderResponse;open:boolean;onToggle:()=>void;history?:OrderStatusHistoryResponse[];historyLoading:boolean;historyError:string}){
 return <article className="order-card"><button className="order-card-head" onClick={onToggle} aria-expanded={open}><span><b>Order #{order.id}</b><small>{new Date(order.createdAt).toLocaleString()}</small></span><span className="status-pill good">{order.status}</span><b>{amount(order.totalAmount)}</b><ChevronDown className={open?'rotate':''} size={18}/></button>{open&&<div className="order-card-body"><div className="order-items">{order.items.map((item)=><div key={item.productId}><span>{item.productName} × {item.quantity}</span><b>{amount(item.subtotal)}</b></div>)}</div>{historyLoading?<div className="admin-loading">Loading status history…</div>:historyError?<div className="admin-error">{historyError}</div>:<div className="history-list">{history?.map((event)=><div key={event.id}><span className="history-dot"/><div><b>{event.newStatus}</b><small>{new Date(event.changedAt).toLocaleString()}</small></div></div>)}</div>}</div>}</article>;
}
