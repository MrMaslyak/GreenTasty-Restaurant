import bgImage from './background.jpg';
import LocationsList from "./LocationsList";
import DishesList from "./DishesList";
import { Link } from "react-router-dom";
import logo from "../auth/logo.svg";
import React from "react";

const Homepage = () => {
  const menuURL = import.meta.env.VITE_MENU_URL;

  return (
    <div className="min-h-screen w-full bg-neutral-100">
      <div
        className="w-full h-[404px] bg-cover bg-center"
        style={{ backgroundImage: `url(${bgImage})` }}
      >
        <div className="w-full max-w-[1440px] mx-auto h-full relative px-10">
          <div className="max-w-[500px] text-white flex flex-col gap-10 top-10 absolute">
            <h1 className="text-h1 text-green-200">Green & Tasty</h1>
            <div className='flex flex-col gap-3'>
              <p className='text-body text-neutral-0'>A network of restaurants in Tbilisi, Georgia, offering fresh,
                locally sourced dishes with a focus on health and sustainability.</p>
              <p className='text-body text-neutral-0'>Our diverse menu includes vegetarian and vegan options, crafted to
                highlight the rich flavors of Georgian cuisine with a modern twist.</p>
            </div>
            <Link to='/menu'
                  className="bg-green-200 w-full h-[56px] text-neutral-0 py-2 px-4 rounded-lg hover:bg-green-300 flex items-center justify-center text-button">
              View Menu
            </Link>
          </div>
        </div>
      </div>

      <div className="w-full max-w-[1440px] mx-auto flex flex-col gap-[64px] px-10 mt-16">
        <DishesList/>
        <LocationsList/>
      </div>

      <Link
        to={menuURL}
        target="_blank"
        rel="noopener noreferrer"
        className='fixed right-[35px] bottom-[55px] bg-neutral-0 rounded-full border border-green-200 py-1 px-2 flex items-center justify-center gap-2 text-green-200 hover:bg-green-100'>
        <img src={logo} alt="Company Logo" className='h-[48px] w-[48px]'/>
        <h3 className='text-h3'>Menu</h3>
      </Link>
    </div>
  );
};

export default Homepage;
