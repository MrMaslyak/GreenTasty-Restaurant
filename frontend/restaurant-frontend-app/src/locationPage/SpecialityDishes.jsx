import { useSpecialityDishes } from "./api";
import DishCard from "../homepage/DishCard";
import ListLoader from "../menuPage/ListLoader";

const SpecialityDishes = ({ locationId }) => {
  const { data, isError, isLoading } = useSpecialityDishes(locationId);

  if (isError) {
    return (<p className='text-body-bold'>Error loading dishes.</p>);
  }

  return (
    <div className='w-full flex flex-col justify-center gap-10'>
      <h2 className='text-h2'>Specialty Dishes</h2>

      {isLoading && <ListLoader height={'min-h-[304px]'}/>}
      <div className='grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-8'>
        {!isLoading && (!data || data.length === 0) ?
          (<div className='text-body-bold text-nowrap'>There is no specialty dishes for this locations.</div>)
          : data?.map((dish, index) => (
            <DishCard dish={dish} key={dish.id} index={index}/>
          ))}
      </div>
    </div>
  );
};

export default SpecialityDishes;
