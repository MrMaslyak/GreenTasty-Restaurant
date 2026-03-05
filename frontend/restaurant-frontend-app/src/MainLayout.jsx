import React from 'react';
import { Outlet } from 'react-router-dom';
import Header from "./header";

const MainLayout = () => {
  return (
    <>
      <Header />
      <main className="py-[72px]">
        <Outlet />
      </main>
    </>
  );
};

export default MainLayout;
