import { useState } from "react";
import { useQueryClient } from "@tanstack/react-query";
import { getAvailableTables, useDeleteBooking } from "../bookTablePage/api";
import { parseUtcTimeRange, isToday, getNextAvailableSlot } from "../bookTablePage/formatTime";

const useReservationActions = () => {
  const queryClient = useQueryClient();
  const { mutate: deleteBooking } = useDeleteBooking();

  const [editingReservation, setEditingReservation] = useState(null);

  const handleCancel = (id) => {
    deleteBooking(id, {
      onSuccess: () => {
        queryClient.invalidateQueries({ queryKey: ['reservations'] });
      },
    });
  };

  const handleEdit = async (item) => {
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
        queryFn: () => getAvailableTables(params),
      });

      const currentTable = tables.find(t => t.tableNumber === item.tableNumber);
      let availableSlots = currentTable ? [...currentTable.availableSlots] : [];

      if (timeFrom && timeTo && !availableSlots.includes(parsedTimeSlot)) {
        availableSlots.push(parsedTimeSlot);
        availableSlots.sort();
      }

      console.log(item)

      setEditingReservation({
        reservationId: item.reservationId,
        locationId: item.locationId,
        locationAddress: item.locationAddress,
        tableNumber: parseInt(item.tableNumber),
        guests: item.guestsNumber,
        capacity: currentTable?.capacity,
        date: item.date,
        timeFrom,
        timeTo,
        availableSlots,
      });
    } catch (error) {
      console.error("Error loading available time: ", error);
    }
  };

  const closeEdit = () => setEditingReservation(null);

  return { editingReservation, handleCancel, handleEdit, closeEdit };
};

export default useReservationActions;
