import { Link, Navigate, useNavigate } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { ArrowLeft, LogOut } from 'lucide-react';
import { useAppDispatch, useAppSelector } from '../app/hooks';
import { clearIdentity } from '../features/auth/authSlice';
import { authService } from '../services/authService';
import { useState } from 'react';

export default function AccountPage(){
 const storedUser=useAppSelector((s)=>s.auth.user);const roles=useAppSelector((s)=>s.auth.roles);const dispatch=useAppDispatch();const [notice,setNotice]=useState('');const navigate=useNavigate();
 const profile=useQuery({queryKey:['user-profile'],queryFn:authService.me,enabled:Boolean(localStorage.getItem('shopsphere.accessToken')),initialData:storedUser||undefined});const user=storedUser||profile.data;
 if(!localStorage.getItem('shopsphere.accessToken'))return <Navigate to="/login" replace/>;
 const signOut=async()=>{const refreshToken=localStorage.getItem('shopsphere.refreshToken');let signOutNotice='';try{if(refreshToken)await authService.logout(refreshToken);}catch{signOutNotice='The backend could not revoke this token; the browser session was cleared locally.';}finally{localStorage.removeItem('shopsphere.accessToken');localStorage.removeItem('shopsphere.refreshToken');dispatch(clearIdentity());navigate('/login',{replace:true,state:{notice:signOutNotice}});}};
 return <main className="account-page"><Link to="/" className="admin-back"><ArrowLeft size={15}/> Back to ShopSphere</Link><div className="eyebrow muted">YOUR ACCOUNT</div><h1>A familiar <em>place.</em></h1><p className="account-lede">Your account details from the User Service.</p>{notice&&<div className="admin-notice">{notice}</div>}{user?<section className="profile-card"><div className="profile-avatar">{user.firstName?.[0]}{user.lastName?.[0]}</div><div><span>NAME</span><b>{user.firstName} {user.lastName}</b></div><div><span>EMAIL</span><b>{user.email}</b></div><div><span>PHONE</span><b>{user.phone||'Not provided'}</b></div><div><span>ROLES</span><b>{roles.length?roles.join(', '):'No role claim available'}</b></div><div className="profile-actions"><Link className="dark-button" to="/orders">View orders <ArrowLeft className="flip" size={15}/></Link>{roles.includes('ROLE_ADMIN')&&<Link className="dark-button" to="/admin">Open admin</Link>}<button className="text-link" onClick={signOut}><LogOut size={15}/> Sign out</button></div></section>:profile.isPending?<div className="admin-loading">Loading your account…</div>:<div className="admin-error">{profile.error?'Could not load your profile from User Service.':'No profile details are available.'}</div>}<p className="admin-footnote">Profile editing is not included because the app does not expose that feature.</p></main>;
}
