import { lazy, Suspense, useEffect, useState } from 'react';
import { Navigate, Route, Routes } from 'react-router-dom';
import axios from 'axios';
import { LoaderCircle } from 'lucide-react';
import { useAppDispatch } from './app/hooks';
import { clearIdentity, setIdentity, setRoles } from './features/auth/authSlice';
import { authService } from './services/authService';
import { rolesFromToken } from './utils/auth';
const AccountPage=lazy(()=>import('./pages/AccountPage'));
const AdminPage=lazy(()=>import('./pages/AdminPage'));
const AuthPage=lazy(()=>import('./pages/AuthPage'));
const OrdersPage=lazy(()=>import('./pages/OrdersPage'));
const ProductDetailPage=lazy(()=>import('./pages/ProductDetailPage'));
const Storefront=lazy(()=>import('./pages/Storefront').then((module)=>({default:module.Storefront})));

function SessionBootstrap() {
  const dispatch=useAppDispatch();const [ready,setReady]=useState(!localStorage.getItem('shopsphere.accessToken'));const [message,setMessage]=useState('');
  useEffect(()=>{
    const expireSession=()=>{dispatch(clearIdentity());setMessage('Your session expired. Please sign in again.');};
    window.addEventListener('shopsphere:session-expired',expireSession);
    if(!localStorage.getItem('shopsphere.accessToken')){setReady(true);return()=>window.removeEventListener('shopsphere:session-expired',expireSession);}
    dispatch(setRoles(rolesFromToken()));
    let active=true;
    authService.me().then((user)=>{if(active)dispatch(setIdentity({user,roles:rolesFromToken()}));}).catch((error:unknown)=>{
      if(axios.isAxiosError(error)&&error.response?.status===401){localStorage.removeItem('shopsphere.accessToken');localStorage.removeItem('shopsphere.refreshToken');dispatch(clearIdentity());setMessage('Your session expired. Please sign in again.');}
      else setMessage('Your profile could not be refreshed from User Service. Some account actions may be unavailable.');
    }).finally(()=>{if(active)setReady(true);});
    return()=>{active=false;window.removeEventListener('shopsphere:session-expired',expireSession);};
  },[dispatch]);
  if(!ready)return <main className="startup-loading"><LoaderCircle className="spin"/> Restoring your ShopSphere session…</main>;
  return <>{message&&<div className="session-notice" role="status">{message}</div>}<Suspense fallback={<main className="startup-loading"><LoaderCircle className="spin"/> Loading ShopSphere…</main>}><Routes>
    <Route path="/" element={<Storefront/>}/>
    <Route path="/products" element={<Storefront/>}/>
    <Route path="/product/:id" element={<ProductDetailPage/>}/>
    <Route path="/login" element={<AuthPage/>}/>
    <Route path="/account" element={<AccountPage/>}/>
    <Route path="/orders" element={<OrdersPage/>}/>
    <Route path="/admin" element={<AdminPage/>}/>
    <Route path="*" element={<Navigate to="/" replace/>}/>
  </Routes></Suspense></>;
}

export default function App(){return <SessionBootstrap/>;}
