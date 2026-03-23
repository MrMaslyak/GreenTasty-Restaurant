import React, { useState, useRef, useEffect } from 'react';
import logo from '../auth/logo.svg';
import cart from './cart.svg';
import bell from './bell.svg';
import user from './user.svg';
import ProfileMenu from './profileMenu';
import { Link } from "react-router-dom";
import { useAuth } from "../auth/AuthContext";
import Cookies from "js-cookie";
import NavigationLinks from "./NavigationLinks";

const Header = () => {
  const [isProfileOpen, setIsProfileOpen] = useState(false);
  const menuRef = useRef(null);

  const { isAuthenticated } = useAuth();

  const userRole = isAuthenticated ? Cookies.get('role').toLowerCase() : null;

  useEffect(() => {
    const handleClickOutside = (event) => {
      if (menuRef.current && !menuRef.current.contains(event.target)) {
        setIsProfileOpen(false);
      }
    };
    document.addEventListener('mousedown', handleClickOutside);
    return () => document.removeEventListener('mousedown', handleClickOutside);
  }, []);

  return (
    <div className='w-full h-[72px] bg-neutral-0 fixed top-0 border-b border-neutral-200 flex z-40'>

      <div className='flex items-center justify-center gap-3 absolute top-3 left-10'>
        <img src={logo} alt="Company Logo" className='h-[48px] w-[48px]'/>
        <span className="flex gap-1 leading-[24px] text-[24px]">
          <span className="text-green-200">Green </span>
          <span className="text-neutral-900">& Tasty</span>
        </span>
      </div>

      <NavigationLinks/>

      {isAuthenticated ?
        <div className='flex items-center justify-center gap-5 absolute top-1/2 -translate-y-1/2 right-10'>
          {userRole === 'customer' ?
            <button className='hover:opacity-80 transition-opacity' aria-label="Cart">
              <img src={cart} alt='Cart Icon'/>
            </button>
            :
            <button className='hover:opacity-80 transition-opacity' aria-label="Notifications">
              <img src={bell} alt='Notification Icon'/>
            </button>
          }

          <div className='relative flex items-center justify-center' ref={menuRef}>
            <button
              className='hover:opacity-80 transition-opacity'
              onClick={() => setIsProfileOpen(!isProfileOpen)}
              aria-expanded={isProfileOpen}
              aria-label="User Profile"
            >
              <img src={user} alt='Profile Icon'/>
            </button>

            {isProfileOpen && <ProfileMenu/>}
          </div>
        </div> :
        <Link
          to='/auth/sign-in'
          className='absolute top-3 right-10 text-body-bold font-bold text-green-200 border border-green-200 rounded-lg py-2 px-3 hover:bg-green-100'>
          Sign In
        </Link>
      }
    </div>
  );
};

export default Header;
