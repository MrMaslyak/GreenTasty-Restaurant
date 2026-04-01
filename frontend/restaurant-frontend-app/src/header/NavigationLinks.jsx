import React from 'react';
import { Link, useLocation } from 'react-router-dom';
import Cookies from "js-cookie";

export const NAVIGATION_CONFIG = {
  GUEST: [
    { id: 'main', label: 'Main page', path: '/' },
    { id: 'book', label: 'Book a Table', path: '/book' },
  ],
  CUSTOMER: [
    { id: 'main', label: 'Main page', path: '/' },
    { id: 'book', label: 'Book a Table', path: '/book' },
    { id: 'reservations', label: 'Reservations', path: '/reservations' },
  ],
  WAITER: [
    { id: 'reservations', label: 'Reservations', path: '/waiter/reservations' },
    { id: 'menu', label: 'Menu', path: '/menu' },
  ],
  ADMIN: [
    { id: 'reports', label: 'Reports', path: '/admin/reports' },
    { id: 'adminMenu', label: 'Menu', path: '/admin/menu' },
  ]
};

const NavigationLinks = () => {
  const location = useLocation();

  const currentRole = Cookies.get('role') || 'GUEST';
  const links = NAVIGATION_CONFIG[currentRole] || NAVIGATION_CONFIG.GUEST;

  return (
    <div className='flex items-center justify-center gap-4 absolute top-4 left-1/2 -translate-x-1/2'>
      {links.map((link) => {
        const isActive =
          location.pathname === link.path ||
          (link.id === 'main' && location.pathname.startsWith('/locations')) ||
          (link.id === 'main' && location.pathname.startsWith('/menu'));

        return (
          <Link
            key={link.id}
            to={link.path}
            className={`flex items-center justify-center pb-2 cursor-pointer ${
              isActive ? 'border-b-2 border-green-200' : 'hover:text-green-200'
            }`}
          >
            <span className={`text-nav ${isActive ? 'text-green-200' : ''}`}>
              {link.label}
            </span>
          </Link>
        );
      })}
    </div>
  );
};

export default NavigationLinks;
