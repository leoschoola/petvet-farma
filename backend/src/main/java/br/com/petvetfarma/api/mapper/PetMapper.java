package br.com.petvetfarma.api.mapper;

import br.com.petvetfarma.api.dto.PetResponseDTO;
import br.com.petvetfarma.api.dto.RacaResponseDTO;
import br.com.petvetfarma.api.model.Pet;
import br.com.petvetfarma.api.model.Raca;
import org.springframework.stereotype.Component;

@Component
public class PetMapper {

    public PetResponseDTO paraResponse(Pet pet) {
        return new PetResponseDTO(pet.getId(), pet.getCliente().getId(), pet.getNome(), pet.getEspecie(),
                paraResponse(pet.getRaca()), pet.getSexo(), pet.getDataNascimento(), pet.isCastrado());
    }

    public RacaResponseDTO paraResponse(Raca raca) {
        return new RacaResponseDTO(raca.getId(), raca.getEspecie(), raca.getNome());
    }
}
