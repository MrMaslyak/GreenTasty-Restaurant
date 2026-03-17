import bgImage from "../homepage/background.jpg";
import ReservationForm from "./ReservationForm";
import TablesList from "./TablesList";
import { useState } from "react";
import { useLocation } from "react-router-dom";

export const getAvailableTimeSlots = (selectedDate) => {
  const allTimeSlots = [];
  for (let i = 10; i <= 20; i++) {
    allTimeSlots.push(`${i}:00`, `${i}:15`, `${i}:30`, `${i}:45`);
  }

  const now = new Date();
  const today = new Date(now.getTime() - now.getTimezoneOffset() * 60000).toISOString().split('T')[0];

  if (selectedDate === today) {
    const currentTotalMinutes = now.getHours() * 60 + now.getMinutes();
    return allTimeSlots.filter(time => {
      const [hours, minutes] = time.split(':').map(Number);
      return (hours * 60 + minutes) > currentTotalMinutes;
    });
  }

  return allTimeSlots;
};

const BookTablePage = () => {
  const location = useLocation();
  const preselectedLocation = location.state?.locationId;
  const now = new Date();
  const currentDate = new Date(now.getTime() - now.getTimezoneOffset() * 60000).toISOString().split('T')[0];

  const initialSlots = getAvailableTimeSlots(currentDate);
  const initialTime = initialSlots.length > 0 ? initialSlots[0] : '';

  const [appliedFilters, setAppliedFilters] = useState({
    date: currentDate,
    time: initialTime,
    guests: 1,
    locationId: preselectedLocation || null,
  });

  return (
    <div className="min-h-screen w-full bg-neutral-100">
      <div
        className="w-full h-[404px] bg-cover bg-center relative"
        style={{ backgroundImage: `url(${bgImage})` }}
      >
        <div className="absolute inset-0 bg-[rgba(35,30,34,0.8)]"/>

        <div className='relative top-[99px] z-10 w-full max-w-[1360px] mx-auto flex flex-col gap-[22px]'>
          <h2 className='w-full text-h2 text-green-200'>Green & Tasty Restaurants </h2>

          <div className='w-full flex flex-col gap-10'>
            <h1 className='w-full text-h1 text-green-200'>Book a Table</h1>

            <ReservationForm initialFilters={appliedFilters} onSearch={setAppliedFilters}/>
          </div>
        </div>
      </div>

      <TablesList filters={appliedFilters}/>
    </div>
  );
};

export default BookTablePage;
