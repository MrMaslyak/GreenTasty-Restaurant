import {useQueryClient} from '@tanstack/react-query';
import banner from './banner.png'
import logoIcon from './logoIcon.svg';
import Cookies from "js-cookie";
import date from './icons/date.svg';
import location from './icons/location.svg';
import time from './icons/time.svg';
import guests from './icons/guests.svg';
import emptyList from './emptyList.png';
import {Link} from "react-router-dom";
import {useReservations} from "./api";
import {formatDateDisplay, formatTime, parseUtcTimeRange} from "../bookTablePage/formatTime";
import {getAvailableTables, useDeleteBooking} from "../bookTablePage/api";
import {useState} from "react";
import ReservationModal from "../bookTablePage/ReservationModal";

const STATUS_MAP = {
  'RESERVED': 'Reserved',
  'IN_PROGRESS': 'In Progress',
  'FINISHED': 'Finished',
  'CANCELED': 'Canceled',
};

const STATUS_STYLES = {
  'Reserved': 'bg-orange-100',
  'In Progress': 'bg-blue-100',
  'Finished': 'bg-green-100',
  'Canceled': 'bg-red-100',
};

const formatStatus = (raw) => STATUS_MAP[raw] || raw;

const ReservationsPage = () => {
  const queryClient = useQueryClient();
  const {mutate: deleteBooking} = useDeleteBooking();

  const [editingReservation, setEditingReservation] = useState(null);

  const username = Cookies.get('username');
  const role = Cookies.get('role').charAt(0) + Cookies.get('role').slice(1, Cookies.get('role').length).toLowerCase();
  const {data, isLoading, isError} = useReservations();

  const isToday = (dateStr) => {
    const todayStr = new Date().toLocaleDateString('en-CA');
    return dateStr === todayStr;
  };

  const getNextAvailableSlot = () => {
    const now = new Date();
    const currentTotalMinutes = now.getHours() * 60 + now.getMinutes();

    const allMinutes = [];
    for (let h = 10; h <= 20; h++) {
      for (let m = 0; m < 60; m += 15) {
        allMinutes.push(h * 60 + m);
      }
    }

    const nextSlotInMinutes = allMinutes.find(minutes => minutes > currentTotalMinutes);

    if (!nextSlotInMinutes) return '10:00';

    const h = Math.floor(nextSlotInMinutes / 60);
    const m = nextSlotInMinutes % 60;

    return `${h}:${m === 0 ? '00' : m}`;
  };

  const handleCancelReservation = (id) => {
    deleteBooking(id, {
      onSuccess: () => {
        queryClient.invalidateQueries({queryKey: ['reservations']});
      }
    });
  };

  const handleEditClick = async (item) => {
    try {
      const parsedTimeSlot = parseUtcTimeRange(item.timeSlot, item.date);
      const [timeFrom, timeTo] = parsedTimeSlot ? parsedTimeSlot.split('-') : ["", ""];

      let startTimeForApi = '10:00';

      if (isToday(item.date)) {
        const nextSlot = getNextAvailableSlot();

        const [hFrom, mFrom] = timeFrom.split(':').map(Number);

        const fromTotal = hFrom * 60 + mFrom;

        startTimeForApi = fromTotal > (new Date().getHours() * 60 + new Date().getMinutes())
          ? timeFrom
          : nextSlot;
      }

      const params = {
        locationId: item.locationId,
        date: item.date,
        guests: item.guestsNumber,
        time: startTimeForApi,
      };

      const tables = await queryClient.fetchQuery({
        queryKey: ['availableTables', params],
        queryFn: () => getAvailableTables(params)
      });

      const currentTable = tables.find(t => t.tableNumber === item.tableNumber);
      let availableSlots = currentTable ? [...currentTable.availableSlots] : [];

      if (timeFrom && timeTo && !availableSlots.includes(parsedTimeSlot)) {
        availableSlots.push(parsedTimeSlot);
        availableSlots.sort();
      }

      const editData = {
        reservationId: item.reservationId,
        locationId: item.locationId,
        locationAddress: item.locationAddress,
        tableNumber: parseInt(item.tableNumber),
        guests: item.guestsNumber,
        capacity: currentTable.capacity,
        date: item.date,
        timeFrom: timeFrom,
        timeTo: timeTo,
        availableSlots: availableSlots,
      };

      setEditingReservation(editData);

    } catch (error) {
      console.error("Error loading available time: ", error);
    }
  };

  return (
    <div className="min-h-[calc(100vh-108px)] w-full bg-neutral-100 flex flex-col">
      <div
        className="w-full h-[104px] bg-cover bg-center relative opacity-70 flex items-center justify-between px-[40px]"
        style={{backgroundImage: `url(${banner})`}}
      >
        <h2 className='text-h2 text-neutral-0'>Hello, {username} ({role})</h2>
        <img src={logoIcon} alt="Logo Icon"/>
      </div>

      {isLoading && (
        <div className='w-full flex-1 flex items-center justify-center mt-10'>
          <span className='text-h3'>Loading reservations...</span>
        </div>
      )}

      {isError && (
        <div className='w-full flex-1 flex items-center justify-center mt-10'>
          <div className='text-center'>
            <h3 className='text-h3 text-red-500'>Oops, something went wrong.</h3>
            <span className='text-body'>Server is taking too long to respond. Please try again later.</span>
          </div>
        </div>
      )}

      {!isLoading && !isError && data?.length === 0 && (
        <div className='w-full flex-1 flex items-center justify-center mt-10'>
          <div className='flex flex-col gap-10 w-[340px] items-center'>
            <img src={emptyList} alt="Empty List" className='w-[135px] h-[135px]'/>
            <div className='flex flex-col gap-4 w-full'>
              <div className='flex flex-col'>
                <h3 className='text-h3 text-center'>No Reservations</h3>
                <span className='text-body'>Looks like you haven’t made any reservations yet.</span>
              </div>
              <Link to='/book' className='w-full text-center bg-green-200 text-button text-neutral-0 rounded-[8px] h-10 px-4 py-2 hover:bg-green-300'>
                Book a Table
              </Link>
            </div>
          </div>
        </div>
      )}

      {!isLoading && !isError && data?.length > 0 && (
        <div className='w-full max-w-[1360px] mx-auto mt-10 grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-8'>
          {data.map((item) => {
            const status = formatStatus(item.status);

            return (
              <div key={item.reservationId}
                   className='flex flex-col w-[432px] h-[256px] rounded-[24px] p-6 justify-between bg-neutral-0 shadow-neutral-card'>
                <div className='flex w-full justify-between'>
                  <div className='flex flex-col gap-2'>
                    <div className='flex items-center w-full gap-2'>
                      <img src={location} alt=""/>
                      <span className='text-body-bold'>{formatDateDisplay(item.date)}</span>
                    </div>
                    <div className='flex items-center w-full gap-2'>
                      <img src={date} alt=""/>
                      <span className='text-body-bold'>{item.locationAddress}</span>
                    </div>
                    <div className='flex items-center w-full gap-2'>
                      <img src={time} alt=""/>
                      <span className='text-body-bold'>{formatTime(item.timeSlot)}</span>
                    </div>
                    <div className='flex items-center w-full gap-2'>
                      <img src={guests} alt=""/>
                      <span
                        className='text-body-bold'>{item.guestsNumber} Guest{item.guestsNumber === 1 ? '' : 's'}</span>
                    </div>
                  </div>

                  <div
                    className={`flex items-center h-fit justify-center rounded-[8px] px-3 ${STATUS_STYLES[status] || 'bg-neutral-200'}`}>
                    <span className='text-caption'>{status}</span>
                  </div>
                </div>

                <div className='w-full flex gap-4 justify-end'>
                  {status === 'Reserved' && (
                    <div className='flex items-center gap-4'>
                      <button onClick={() => handleCancelReservation(item.reservationId)}
                              className='h-8 border-b border-neutral-900 py-1 text-neutral-900 text-button-light hover:text-green-200 hover:border-green-200'>
                        Cancel
                      </button>
                      <button onClick={() => handleEditClick(item)}
                              className='text-button text-green-200 px-3 py-2 border border-green-200 bg-neutral-0 rounded-[8px] w-[103px] hover:bg-green-100'>
                        Edit
                      </button>
                    </div>
                  )}

                  {(status === 'In Progress' || status === 'Finished') && (
                    <button
                      className='text-button text-green-200 px-6 py-2 border border-green-200 bg-neutral-0 rounded-[8px] hover:bg-green-100'>
                      Leave Feedback
                    </button>
                  )}
                </div>
              </div>
            );
          })}
        </div>
      )}

      <ReservationModal
        isOpen={!!editingReservation}
        onClose={() => setEditingReservation(null)}
        data={editingReservation}
      />
    </div>
  );
};

export default ReservationsPage;
