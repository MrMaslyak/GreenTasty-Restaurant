import { useState, useEffect } from "react";
import { useLocation, useNavigate } from "react-router-dom";

const useReservationFlow = () => {
  const location = useLocation();
  const navigate = useNavigate();

  const [selectedTable, setSelectedTable] = useState(null);
  const [reservationData, setReservationData] = useState(null);
  const [successData, setSuccessData] = useState(null);

  useEffect(() => {
    if (location.state?.openReservationModal && location.state?.savedModalData) {
      setReservationData(location.state.savedModalData);
      navigate(location.pathname, { replace: true, state: {} });
    }
  }, [location, navigate]);

  const openAllSlots = (table) => setSelectedTable(table);
  const closeAllSlots = () => setSelectedTable(null);

  const openReservation = (table, slot) => {
    const [timeFrom, timeTo] = slot.split('-');

    setReservationData({
      locationId: table.locationId,
      locationAddress: table.locationAddress,
      tableNumber: table.tableNumber,
      capacity: table.capacity,
      guests: table._guests,
      date: table._date,
      timeFrom,
      timeTo,
      availableSlots: table.availableSlots,
    });

    closeAllSlots();
  };

  const closeReservation = () => setReservationData(null);

  const handleReservationSuccess = (responseData) => {
    setSuccessData({
      ...reservationData,
      ...responseData,
      reservationId: responseData.id || responseData.reservationId || reservationData.reservationId,
    });
  };

  const closeSuccess = () => setSuccessData(null);

  const handleEditFromSuccess = () => {
    const timeString = successData.time || successData.timeSlot;
    const [timeFrom, timeTo] = timeString
      ? timeString.split('-')
      : [successData.timeFrom, successData.timeTo];

    setReservationData({
      ...successData,
      timeFrom,
      timeTo,
    });

    setSuccessData(null);
  };

  return {
    selectedTable,
    reservationData,
    successData,
    openAllSlots,
    closeAllSlots,
    openReservation,
    closeReservation,
    handleReservationSuccess,
    closeSuccess,
    handleEditFromSuccess,
  };
};

export default useReservationFlow;
