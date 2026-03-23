import { useParams } from "react-router-dom";
import { useLocations } from "../homepage/api";
import Feedbacks from "./Feedbacks";
import SpecialityDishes from "./SpecialityDishes";
import LocationDescription from "./LocationDescription";
import ListLoader from "../menuPage/ListLoader";

const LocationPage = () => {
  const { id } = useParams();
  const { data, isLoading, isError } = useLocations();

  const location = data?.find(loc => loc.id === id);

  if (isLoading) {
    return (
      <div className="w-full bg-neutral-100 px-10 flex flex-col gap-8">
        <ListLoader height='min-h-screen'/>
      </div>
    );
  }

  if (isError || !location) {
    return (
      <div className="w-full bg-neutral-100 px-10 flex flex-col gap-8">
        <h2 className='text-h2 text-red-500'>Loading not found</h2>;
      </div>
    );
  }

  return (
    <div className="w-full bg-neutral-100 px-10 flex flex-col gap-8">
      <LocationDescription location={location}/>

      <div className='w-full max-w-[1360px] mx-auto flex flex-col justify-center gap-[64px] mt-[40px]'>
        <SpecialityDishes locationId={id}/>
        <Feedbacks locationId={id}/>
      </div>
    </div>
  );
};

export default LocationPage;
