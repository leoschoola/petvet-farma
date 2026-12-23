import { requisicao } from './config';
import type { Cliente, ClientePedido, ClienteResumo, Pet, PetPedido, Raca, Especie } from './tipos';

export function buscarClientes(busca: string): Promise<ClienteResumo[]> {
  return requisicao(`/clientes?busca=${encodeURIComponent(busca)}`);
}

export function cadastrarCliente(pedido: ClientePedido & { cpf: string }): Promise<Cliente> {
  return requisicao('/clientes', { method: 'POST', body: JSON.stringify(pedido) });
}

export function buscarCliente(id: number): Promise<Cliente> {
  return requisicao(`/clientes/${id}`);
}

export function atualizarCliente(id: number, pedido: ClientePedido): Promise<Cliente> {
  return requisicao(`/clientes/${id}`, { method: 'PUT', body: JSON.stringify(pedido) });
}

/** O que se perde com a exclusão, para avisar antes. */
export function previaDaExclusao(id: number): Promise<{ creditoPerdido: number }> {
  return requisicao(`/clientes/${id}/anonimizacao`);
}

/** LGPD: remove os dados pessoais, sem volta. A senha é a de quem está pedindo (o cliente ou o dono). */
export function excluirCadastro(id: number, senha: string): Promise<void> {
  return requisicao(`/clientes/${id}/anonimizacao`, { method: 'POST', body: JSON.stringify({ senha }) });
}

export function listarPets(clienteId: number): Promise<Pet[]> {
  return requisicao(`/clientes/${clienteId}/pets`);
}

export function cadastrarPet(clienteId: number, pedido: PetPedido): Promise<Pet> {
  return requisicao(`/clientes/${clienteId}/pets`, { method: 'POST', body: JSON.stringify(pedido) });
}

export function atualizarPet(petId: number, pedido: PetPedido): Promise<Pet> {
  return requisicao(`/pets/${petId}`, { method: 'PUT', body: JSON.stringify(pedido) });
}

export function desativarPet(petId: number): Promise<void> {
  return requisicao(`/pets/${petId}`, { method: 'DELETE' });
}

export function listarRacas(especie: Especie): Promise<Raca[]> {
  return requisicao(`/racas?especie=${especie}`);
}
