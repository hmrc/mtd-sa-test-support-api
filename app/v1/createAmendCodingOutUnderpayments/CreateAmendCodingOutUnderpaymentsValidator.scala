/*
 * Copyright 2026 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package v1.createAmendCodingOutUnderpayments

import api.controllers.validators.Validator
import api.controllers.validators.resolvers.{ResolveDetailedTaxYear, ResolveNino, ResolveNonEmptyJsonObject}
import api.models.domain.TaxYear
import api.models.errors.MtdError
import cats.data.Validated
import cats.implicits.catsSyntaxTuple3Semigroupal
import play.api.libs.json.JsValue
import v1.createAmendCodingOutUnderpayments.CreateAmendCodingOutUnderpaymentsRulesValidator.validateBusinessRules
import v1.createAmendCodingOutUnderpayments.model.request.{CreateAmendCodingOutUnderpaymentsRequestBody, CreateAmendCodingOutUnderpaymentsRequestData}

import javax.inject.Inject

class CreateAmendCodingOutUnderpaymentsValidator @Inject() (nino: String, taxYear: String, body: JsValue)
    extends Validator[CreateAmendCodingOutUnderpaymentsRequestData] {

  private val resolveJson = ResolveNonEmptyJsonObject.strictResolver[CreateAmendCodingOutUnderpaymentsRequestBody]

  private val resolveTaxYear = ResolveDetailedTaxYear(minimumTaxYear = TaxYear.fromMtd("2026-27"))

  def validate: Validated[Seq[MtdError], CreateAmendCodingOutUnderpaymentsRequestData] =
    (
      ResolveNino(nino),
      resolveTaxYear(taxYear),
      resolveJson(body)
    ).mapN(CreateAmendCodingOutUnderpaymentsRequestData.apply) andThen validateBusinessRules

}
